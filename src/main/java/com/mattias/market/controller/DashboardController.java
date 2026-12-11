package com.mattias.market.controller;

import com.mattias.market.model.ActivoFinanciero;
import com.mattias.market.service.ApiService;
import com.mattias.market.service.ApiLimitException;
import com.mattias.market.service.CalculadoraInversion;
import com.mattias.market.service.DatabaseManager;

import javafx.application.Platform;
import javafx.concurrent.Task;
import javafx.fxml.FXML;
import javafx.scene.Node;
import javafx.scene.chart.AreaChart;
import javafx.scene.chart.CategoryAxis;
import javafx.scene.chart.NumberAxis;
import javafx.scene.chart.XYChart;
import javafx.scene.control.Label;
import javafx.scene.control.Slider;
import javafx.scene.control.TextField;
import javafx.scene.control.ContextMenu;
import javafx.scene.control.MenuItem;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.input.KeyCode;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.Statement;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;
import java.io.InputStream;

public class DashboardController {

    @FXML private TextField searchField;
    @FXML private GridPane watchlistGrid;
    @FXML private VBox newsList;
    @FXML private ImageView companyLogo;
    @FXML private Label companyName;
    @FXML private Label currentPrice;
    @FXML private Label priceChange;
    @FXML private AreaChart<String, Number> mainChart;
    @FXML private CategoryAxis xAxis;
    @FXML private NumberAxis yAxis;
    @FXML private Label statMax;
    @FXML private Label statMin;
    @FXML private Label statVol;
    @FXML private Slider investmentSlider; 
    @FXML private Slider timeSlider;
    @FXML private TextField initialInvestmentField;
    @FXML private TextField monthlyContributionField;
    @FXML private Label projectionLabel;
    @FXML private Label projectionSubLabel;
    @FXML private Label profitLabel;
    @FXML private VBox aiChatArea;
    @FXML private TextField aiInputField;
    
    @FXML private javafx.scene.control.Button btn1Y;
    @FXML private javafx.scene.control.Button btn5Y;
    @FXML private javafx.scene.control.Button btn10Y;
    @FXML private javafx.scene.control.Button btn20Y;
    @FXML private javafx.scene.control.Button btn30Y;
    @FXML private javafx.scene.control.Button btn50Y;

    private ApiService apiService;
    private double currentSelectedYield = 0.08; 
    private String currentTicker = "NVDA"; 
    
    private List<String> currentWatchlist = new ArrayList<>(List.of("AAPL", "TSLA", "MSFT", "NVDA"));
    private ContextMenu searchSuggestionsMenu = new ContextMenu();
    private final List<String> popularTickers = List.of(
        "AAPL - Apple Inc.", "MSFT - Microsoft Corp.", "NVDA - NVIDIA Corp.",
        "TSLA - Tesla Inc.", "AMZN - Amazon.com Inc.", "GOOGL - Alphabet Inc.",
        "META - Meta Platforms", "NFLX - Netflix Inc.", "BRK.B - Berkshire Hathaway",
        "LLY - Eli Lilly", "JPM - JPMorgan Chase", "V - Visa Inc.",
        "JNJ - Johnson & Johnson", "UNH - UnitedHealth Group", "MA - Mastercard Inc.",
        "PG - Procter & Gamble", "HD - Home Depot", "AVGO - Broadcom Inc.",
        "CVX - Chevron Corp.", "PEP - PepsiCo Inc."
    );

    @FXML
    public void initialize() {
        // Limpieza de UI
        companyName.setText("---");
        currentPrice.setText("---");
        priceChange.setText("---");
        statMax.setText("---");
        statMin.setText("---");
        statVol.setText("---");
        mainChart.getData().clear();

        apiService = new ApiService();
        DatabaseManager.initializeDatabase();

        // 1. Buscador Real
        setupAutocomplete();
        searchField.setOnKeyPressed(event -> {
            if (event.getCode() == KeyCode.ENTER) {
                searchSuggestionsMenu.hide();
                seleccionarEmpresa(searchField.getText());
            }
        });

        // 2. Calculadora Dinámica
        setupCalculadoraListeners();

        // 3. Watchlist Real (Carga Secuencial Anti-Bloqueo)
        loadWatchlistFromDB();

        // 4. Simulación Gemini
        setupGeminiChat();
    }

    private void setupAutocomplete() {
        searchField.textProperty().addListener((observable, oldValue, newValue) -> {
            if (newValue == null || newValue.trim().isEmpty()) {
                searchSuggestionsMenu.hide();
                return;
            }
            
            String query = newValue.toLowerCase().trim();
            searchSuggestionsMenu.getItems().clear();
            
            for (String item : popularTickers) {
                if (item.toLowerCase().contains(query)) {
                    MenuItem menuItem = new MenuItem(item);
                    menuItem.setOnAction(e -> {
                        String ticker = item.split("-")[0].trim();
                        searchField.setText(ticker);
                        searchSuggestionsMenu.hide();
                        seleccionarEmpresa(ticker);
                    });
                    searchSuggestionsMenu.getItems().add(menuItem);
                }
            }
            
            if (!searchSuggestionsMenu.getItems().isEmpty()) {
                if (!searchSuggestionsMenu.isShowing()) {
                    searchSuggestionsMenu.show(searchField, javafx.geometry.Side.BOTTOM, 0, 0);
                }
            } else {
                searchSuggestionsMenu.hide();
            }
        });
    }

    /**
     * Módulo de Decisión de Caché o API
     * Compara fechas en la DB local (SQL) vs fecha del sistema para evitar quemar el límite de API.
     */
    private ActivoFinanciero obtenerDatosActivo(String ticker, boolean[] apiCalled) throws Exception {
        String fechaHoy = LocalDate.now().toString();
        
        ActivoFinanciero cached = DatabaseManager.getActivoCache(ticker, fechaHoy);
        if (cached != null) {
            return cached;
        }

        ActivoFinanciero activo = apiService.obtenerDatosActuales(ticker);
        DatabaseManager.saveActivoCache(activo, fechaHoy);
        if (apiCalled != null && apiCalled.length > 0) apiCalled[0] = true;
        
        return activo;
    }

    private Map<String, BigDecimal> obtenerHistorial(String ticker, boolean[] apiCalled) throws Exception {
        Map<String, BigDecimal> historial = DatabaseManager.getHistorial(ticker);
        if (historial != null && !historial.isEmpty()) {
            return historial;
        }
        
        historial = apiService.obtenerHistorialSemanal(ticker);
        DatabaseManager.saveHistorial(ticker, historial);
        if (apiCalled != null && apiCalled.length > 0) apiCalled[0] = true;
        
        return historial;
    }

    private void seleccionarEmpresa(String tickerInput) {
        if (tickerInput == null || tickerInput.trim().isEmpty()) return;
        final String ticker = tickerInput.trim().toUpperCase();
        this.currentTicker = ticker;

        // Limpiar interfaz (Transparencia Total)
        companyName.setText("Cargando datos de " + ticker + "...");
        currentPrice.setText("---");
        priceChange.setText("---");
        mainChart.getData().clear(); 
        cargarLogo(ticker, companyLogo);

        actualizarSeleccionWatchlist(ticker);

        Task<DatosMercado> fetchTask = new Task<>() {
            @Override
            protected DatosMercado call() throws Exception {
                boolean[] apiCalled = new boolean[]{false};
                ActivoFinanciero activo = obtenerDatosActivo(ticker, apiCalled);
                
                if (apiCalled[0]) {
                    // Si se llamó a la API, hacemos una pausa para no quemar el rate limit (5 por minuto)
                    Thread.sleep(5000);
                }
                
                // Reiniciamos la bandera
                apiCalled[0] = false;
                Map<String, BigDecimal> historial = obtenerHistorial(ticker, apiCalled);
                
                return new DatosMercado(activo, historial);
            }
        };

        fetchTask.setOnSucceeded(e -> {
            DatosMercado datos = fetchTask.getValue();
            updateMainDashboard(datos.activo, datos.historial);
            calcularProyeccion(); 
            
            if (!currentWatchlist.contains(ticker)) {
                currentWatchlist.add(0, ticker);
                if (currentWatchlist.size() > 4) {
                    currentWatchlist.remove(4);
                }
                loadWatchlistFromDB(); // Refresca las 4 tarjetas (ahora 100% desde caché local)
            } else {
                actualizarSeleccionWatchlist(ticker);
            }
        });

        fetchTask.setOnFailed(e -> {
            Throwable error = fetchTask.getException();
            currentPrice.setText("---");
            mainChart.getData().clear(); 

            if (error instanceof ApiLimitException || 
               (error.getCause() != null && error.getCause() instanceof ApiLimitException)) {
                companyName.setText("Límite de API Excedido");
                priceChange.setText("Por favor, espera 1 minuto.");
                priceChange.getStyleClass().remove("price-green-small");
                priceChange.getStyleClass().add("price-red-small");
            } else {
                companyName.setText("Error cargando " + ticker);
                priceChange.setText("No hay datos disponibles");
            }
            error.printStackTrace();
        });

        Thread searchThread = new Thread(fetchTask);
        searchThread.setDaemon(true);
        searchThread.start();
    }

    private void cargarLogo(String ticker, ImageView imageView) {
        // 1. Intentar cargar imagen local primero
        try {
            java.net.URL imageUrl = getClass().getResource("/com/mattias/market/view/images/" + ticker.toUpperCase() + ".png");
            if (imageUrl != null) {
                Platform.runLater(() -> imageView.setImage(new Image(imageUrl.toExternalForm())));
                return;
            }
        } catch (Exception e) {
            System.err.println("Imagen local no encontrada para: " + ticker);
        }

        // 2. Fallback a la red (Clearbit / UI-Avatars) si no hay local
        String domain = obtenerDominio(ticker);
        String clearbitUrl = "https://logo.clearbit.com/" + domain;
        
        Task<Image> logoTask = new Task<>() {
            @Override
            protected Image call() throws Exception {
                OkHttpClient client = new OkHttpClient();
                Request request = new Request.Builder()
                        .url(clearbitUrl)
                        .addHeader("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64)")
                        .build();

                try (Response response = client.newCall(request).execute()) {
                    if (!response.isSuccessful() || response.body() == null) {
                        throw new RuntimeException("Error HTTP: " + response.code());
                    }
                    InputStream is = response.body().byteStream();
                    return new Image(is); 
                }
            }
        };

        logoTask.setOnSucceeded(e -> {
            if (logoTask.getValue() != null) {
                imageView.setImage(logoTask.getValue());
            }
        });

        logoTask.setOnFailed(e -> {
            String uiAvatarUrl = "https://ui-avatars.com/api/?name=" + ticker + "&background=188038&color=fff&rounded=true&bold=true";
            imageView.setImage(new Image(uiAvatarUrl, true));
        });

        Thread t = new Thread(logoTask);
        t.setDaemon(true);
        t.start();
    }

    private String obtenerDominio(String ticker) {
        switch (ticker.toUpperCase()) {
            case "AAPL": return "apple.com";
            case "TSLA": return "tesla.com";
            case "MSFT": return "microsoft.com";
            case "NVDA": return "nvidia.com";
            case "GOOGL": return "abc.xyz";
            case "AMZN": return "amazon.com";
            case "META": return "meta.com";
            case "NFLX": return "netflix.com";
            default: return ticker.toLowerCase() + ".com"; 
        }
    }

    private void actualizarSeleccionWatchlist(String ticker) {
        if (watchlistGrid == null) return;
        for (Node node : watchlistGrid.getChildren()) {
            if (node instanceof VBox) {
                node.getStyleClass().remove("glass-card-selected");
                if (ticker.equals(node.getUserData())) {
                    node.getStyleClass().add("glass-card-selected");
                }
            }
        }
    }

    private void updateMainDashboard(ActivoFinanciero activo, Map<String, BigDecimal> historial) {
        companyName.setText(activo.getNombre() != null && !activo.getNombre().equals(activo.getTicker()) 
                ? activo.getNombre() : activo.getTicker() + " Corporation");
        
        currentPrice.setText(String.format("USD %.2f", activo.getPrecioActual()));

        double varPorcentual = activo.getVariacionPorcentual();
        double varAbsoluta = activo.getVariacionPrecio();
        String signo = varAbsoluta >= 0 ? "+" : "";
        priceChange.setText(String.format("%s%.2f%% (%sUSD %.2f)", signo, varPorcentual, signo, varAbsoluta));

        if (varAbsoluta >= 0) {
            priceChange.getStyleClass().remove("price-red-small");
            priceChange.getStyleClass().add("price-green-small");
        } else {
            priceChange.getStyleClass().remove("price-green-small");
            priceChange.getStyleClass().add("price-red-small");
        }

        statMax.setText(String.format("USD %.2f", activo.getMaximoDiario()));
        statMin.setText(String.format("USD %.2f", activo.getMinimoDiario()));
        statVol.setText(formatVolume(activo.getVolumen()));

        XYChart.Series<String, Number> series = new XYChart.Series<>();
        List<Map.Entry<String, BigDecimal>> list = new ArrayList<>(historial.entrySet());
        for (int i = list.size() - 1; i >= 0; i--) {
            Map.Entry<String, BigDecimal> entry = list.get(i);
            String shortDate = entry.getKey().substring(5); 
            series.getData().add(new XYChart.Data<>(shortDate, entry.getValue().doubleValue()));
        }

        mainChart.getData().add(series);
    }

    private String formatVolume(long volume) {
        if (volume > 1_000_000) return (volume / 1_000_000) + "M";
        if (volume > 1_000) return (volume / 1_000) + "K";
        return String.valueOf(volume);
    }

    private void setupCalculadoraListeners() {
        if (investmentSlider != null) {
            investmentSlider.valueProperty().addListener((obs, oldVal, newVal) -> calcularProyeccion());
        }
        if (timeSlider != null) {
            timeSlider.valueProperty().addListener((obs, oldVal, newVal) -> calcularProyeccion());
        }
        if (initialInvestmentField != null) {
            initialInvestmentField.textProperty().addListener((obs, oldVal, newVal) -> calcularProyeccion());
        }
        if (monthlyContributionField != null) {
            monthlyContributionField.textProperty().addListener((obs, oldVal, newVal) -> calcularProyeccion());
        }
        
        if (btn1Y != null) btn1Y.setOnAction(e -> setHorizon(1, btn1Y));
        if (btn5Y != null) btn5Y.setOnAction(e -> setHorizon(5, btn5Y));
        if (btn10Y != null) btn10Y.setOnAction(e -> setHorizon(10, btn10Y));
        if (btn20Y != null) btn20Y.setOnAction(e -> setHorizon(20, btn20Y));
        if (btn30Y != null) btn30Y.setOnAction(e -> setHorizon(30, btn30Y));
        if (btn50Y != null) btn50Y.setOnAction(e -> setHorizon(50, btn50Y));
    }

    private void setHorizon(int years, javafx.scene.control.Button activeBtn) {
        if (timeSlider != null) timeSlider.setValue(years);
        
        javafx.scene.control.Button[] btns = {btn1Y, btn5Y, btn10Y, btn20Y, btn30Y, btn50Y};
        for (javafx.scene.control.Button b : btns) {
            if (b != null) {
                b.getStyleClass().remove("segmented-btn-active");
            }
        }
        if (activeBtn != null) activeBtn.getStyleClass().add("segmented-btn-active");
        
        calcularProyeccion();
    }

    private void calcularProyeccion() {
        double inversionInicial = 10000.0;
        if (initialInvestmentField != null && !initialInvestmentField.getText().isEmpty()) {
            try { inversionInicial = Double.parseDouble(initialInvestmentField.getText().replace(",", "")); } catch (Exception e) {}
        } else if (investmentSlider != null) {
            inversionInicial = investmentSlider.getValue();
        }

        double aporteMensual = 500.0;
        if (monthlyContributionField != null && !monthlyContributionField.getText().isEmpty()) {
            try { aporteMensual = Double.parseDouble(monthlyContributionField.getText().replace(",", "")); } catch (Exception e) {}
        }

        int años = timeSlider != null ? (int) timeSlider.getValue() : 5;

        try {
            BigDecimal resultado = CalculadoraInversion.calcularProyeccion(inversionInicial, aporteMensual, currentSelectedYield, años);
            if (projectionLabel != null) {
                projectionLabel.setText(String.format("%,.2f", resultado));
            }
            if (projectionSubLabel != null) {
                projectionSubLabel.setText("Projected Value (" + años + "Y " + currentTicker + ")");
            }
            if (profitLabel != null) {
                double totalInvertido = inversionInicial + (aporteMensual * 12 * años);
                double ganancia = resultado.doubleValue() - totalInvertido;
                profitLabel.setText(String.format("Profit: USD %,.0f", ganancia));
            }
        } catch (Exception e) {
            if (projectionLabel != null) projectionLabel.setText("Error");
        }
    }

    private void loadWatchlistFromDB() {
        if (watchlistGrid == null) return;
        
        Task<List<ActivoFinanciero>> dbTask = new Task<>() {
            @Override
            protected List<ActivoFinanciero> call() throws Exception {
                List<String> tickers = new ArrayList<>(currentWatchlist);
                List<ActivoFinanciero> activos = new ArrayList<>();
                String fechaHoy = LocalDate.now().toString();
                
                for (String ticker : tickers) {
                    try {
                            ActivoFinanciero cached = DatabaseManager.getActivoCache(ticker, fechaHoy);
                            if (cached != null) {
                                activos.add(cached);
                            } else {
                                // Hit API and wait 5 seconds only if we actually hit the API
                                boolean[] apiCalled = new boolean[]{false};
                                ActivoFinanciero activo = obtenerDatosActivo(ticker, apiCalled);
                                activos.add(activo);
                                if (apiCalled[0]) {
                                    Thread.sleep(5000);
                                }
                            }
                    } catch (Exception e) {
                        e.printStackTrace();
                        ActivoFinanciero activoError = new ActivoFinanciero();
                        activoError.setTicker(ticker);
                        activoError.setPrecioActual(-1.0);
                        activos.add(activoError);
                    }
                }
                return activos;
            }
        };

        dbTask.setOnSucceeded(e -> {
            List<ActivoFinanciero> activos = dbTask.getValue();
            watchlistGrid.getChildren().clear();
            int col = 0, row = 0;
            for (ActivoFinanciero activo : activos) {
                VBox card = createWatchlistCard(activo);
                watchlistGrid.add(card, col, row);
                col++;
                if (col > 1) {
                    col = 0;
                    row++;
                }
            }
            
            actualizarSeleccionWatchlist(currentTicker);
            
            // Cargar el Hero Data con el primer ticker si es inicio de app
            if (companyName.getText().equals("---") && !activos.isEmpty() && activos.get(0).getPrecioActual() >= 0) {
                 seleccionarEmpresa(activos.get(0).getTicker());
            }
        });

        Thread dbThread = new Thread(dbTask);
        dbThread.setDaemon(true);
        dbThread.start();
    }

    private VBox createWatchlistCard(ActivoFinanciero activo) {
        String ticker = activo.getTicker();
        VBox vbox = new VBox();
        vbox.getStyleClass().add("glass-card");
        vbox.setUserData(ticker); 
        vbox.setSpacing(8);
        vbox.setPadding(new javafx.geometry.Insets(12, 12, 10, 12));

        vbox.setOnMouseClicked(e -> seleccionarEmpresa(ticker));

        HBox topHBox = new HBox();
        topHBox.setAlignment(javafx.geometry.Pos.CENTER_LEFT);
        topHBox.setSpacing(8);

        HBox logoFrame = new HBox();
        logoFrame.getStyleClass().add("logo-frame");
        ImageView logo = new ImageView();
        logo.setFitWidth(40);
        logo.setFitHeight(40);
        logo.setPreserveRatio(true);
        javafx.scene.shape.Circle clip = new javafx.scene.shape.Circle(20, 20, 20);
        logo.setClip(clip);
        cargarLogo(ticker, logo);
        logoFrame.getChildren().add(logo);

        VBox textVBox = new VBox();
        Label tickerLabel = new Label(ticker);
        tickerLabel.getStyleClass().add("ticker-bold");
        
        Label priceLabel = new Label("---");
        priceLabel.getStyleClass().add("price-green-small");
        
        textVBox.getChildren().addAll(tickerLabel, priceLabel);
        topHBox.getChildren().addAll(logoFrame, textVBox);
        
        javafx.scene.shape.Polyline polyline = new javafx.scene.shape.Polyline();
        polyline.getPoints().addAll(0.0, 15.0, 15.0, 10.0, 30.0, 12.0, 45.0, 5.0, 60.0, 0.0, 75.0, 5.0);
        polyline.setStroke(javafx.scene.paint.Color.web("#188038"));
        polyline.setStrokeWidth(2);
        polyline.setFill(javafx.scene.paint.Color.TRANSPARENT);

        vbox.getChildren().addAll(topHBox, polyline);

        // Si el precio es válido y positivo, es una carga limpia (API o Caché)
        if (activo.getPrecioActual() >= 0) {
            priceLabel.setText(String.format("USD %.2f", activo.getPrecioActual()));
            if (activo.getVariacionPrecio() < 0) {
                priceLabel.getStyleClass().remove("price-green-small");
                priceLabel.getStyleClass().add("price-red-small");
                polyline.setStroke(javafx.scene.paint.Color.web("#d93025"));
            }
        } else {
            // Si es -1, es que nuestra caché falló y la API rebotó la carga. Transparencia de red.
            priceLabel.setText("Límite/Error API");
            priceLabel.getStyleClass().remove("price-green-small");
            priceLabel.getStyleClass().add("price-red-small");
            polyline.setStroke(javafx.scene.paint.Color.web("#d93025"));
        }

        return vbox;
    }

    private void setupGeminiChat() {
        if (aiInputField == null || aiChatArea == null) return;
        
        aiInputField.setOnKeyPressed(event -> {
            if (event.getCode() == KeyCode.ENTER) {
                String message = aiInputField.getText();
                if (message.trim().isEmpty()) return;

                HBox userBox = new HBox();
                userBox.setAlignment(javafx.geometry.Pos.CENTER_RIGHT);
                Label userLabel = new Label(message);
                userLabel.getStyleClass().add("chat-bubble-user");
                userLabel.setWrapText(true);
                userBox.getChildren().add(userLabel);
                aiChatArea.getChildren().add(userBox);
                
                aiInputField.clear();

                Task<String> aiTask = new Task<>() {
                    @Override
                    protected String call() throws Exception {
                        String promptFinal = "Actúa como un analista financiero. Ticker actual: " + currentTicker + ". Usuario pregunta: " + message;
                        return apiService.consultarGemini(promptFinal);
                    }
                };
                aiTask.setOnSucceeded(e -> {
                    HBox aiBox = new HBox();
                    aiBox.setAlignment(javafx.geometry.Pos.TOP_LEFT);
                    aiBox.setSpacing(10);
                    Label icon = new Label("✨");
                    icon.getStyleClass().add("stars-icon");
                    Label aiLabel = new Label(aiTask.getValue());
                    aiLabel.getStyleClass().add("chat-bubble-ai");
                    aiLabel.setWrapText(true);
                    aiBox.getChildren().addAll(icon, aiLabel);
                    aiChatArea.getChildren().add(aiBox);
                });
                aiTask.setOnFailed(e -> {
                    // ¡Añade estas dos líneas para ver el error real en Eclipse!
                    Throwable errorReal = aiTask.getException();
                    if (errorReal != null) errorReal.printStackTrace();

                    HBox aiBox = new HBox();
                    aiBox.setAlignment(javafx.geometry.Pos.TOP_LEFT);
                    aiBox.setSpacing(10);
                    Label icon = new Label("⚠️");
                    Label aiLabel = new Label("Error conectando a Gemini.");
                    aiLabel.getStyleClass().add("chat-bubble-ai");
                    aiBox.getChildren().addAll(icon, aiLabel);
                    aiChatArea.getChildren().add(aiBox);
                });
                Thread aiThread = new Thread(aiTask);
                aiThread.setDaemon(true);
                aiThread.start();
            }
        });
    }

    private static class DatosMercado {
        ActivoFinanciero activo;
        Map<String, BigDecimal> historial;
        DatosMercado(ActivoFinanciero activo, Map<String, BigDecimal> historial) {
            this.activo = activo;
            this.historial = historial;
        }
    }
}