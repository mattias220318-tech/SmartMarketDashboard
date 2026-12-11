package com.mattias.market.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.mattias.market.model.ActivoFinanciero;
import okhttp3.MediaType;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.RequestBody;
import okhttp3.Response;
import okhttp3.Call;
import okhttp3.Callback;

import java.io.IOException;
import java.math.BigDecimal;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.TimeUnit;

/**
 * Servicio encargado de gestionar las comunicaciones con las APIs externas de Twelve Data y Google Gemini.
 * Proporciona métodos para obtener cotizaciones en tiempo real y datos históricos.
 * Utiliza OkHttp para la conectividad y Jackson para el procesamiento de JSON.
 */
public class ApiService {

    private static final String BASE_URL = "https://api.twelvedata.com";
    private static final String API_KEY = System.getenv().getOrDefault("TWELVE_DATA_API_KEY", "");
    private static final String GEMINI_API_KEY = System.getenv().getOrDefault("GEMINI_API_KEY", "");

    private final OkHttpClient httpClient;
    private final ObjectMapper objectMapper;

    /**
     * Constructor por defecto que inicializa el cliente HTTP y el mapper de JSON.
     * Configura timeouts prudentes para evitar hilos bloqueados en conexiones lentas.
     */
    public ApiService() {
        this.httpClient = new OkHttpClient.Builder()
                .connectTimeout(10, TimeUnit.SECONDS)
                .readTimeout(30, TimeUnit.SECONDS)
                .build();
        this.objectMapper = new ObjectMapper();
    }

    /**
     * Obtiene la cotización actual (Global Quote) para el símbolo especificado.
     *
     * @param ticker El símbolo de la empresa (ej. "AAPL").
     * @return Un objeto {@link ActivoFinanciero} poblado con los datos actuales.
     * @throws IOException Si ocurre un problema de red al contactar la API.
     * @throws RuntimeException Si hay errores en el formato JSON, límite de peticiones o datos faltantes.
     */
    public ActivoFinanciero obtenerDatosActuales(String ticker) throws IOException {
        String url = String.format("%s/quote?symbol=%s&apikey=%s", BASE_URL, ticker, API_KEY);
        Request request = new Request.Builder()
                .url(url)
                .addHeader("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64)")
                .build();

        // Try-with-resources garantiza que el cuerpo de la respuesta se cierre siempre, 
        // evitando fugas de memoria y conexiones zombie.
        try (Response response = httpClient.newCall(request).execute()) {
            if (!response.isSuccessful() || response.body() == null) {
                throw new IOException("Error HTTP: " + response.code());
            }

            String jsonResponse = response.body().string();
            
            
            JsonNode rootNode = objectMapper.readTree(jsonResponse);

            validarRespuesta(rootNode);

            if (rootNode.has("symbol") && rootNode.has("close")) {
                // Parseando los datos utilizando BigDecimal por requerimiento de precisión
                BigDecimal precio = new BigDecimal(rootNode.path("close").asText("0"));
                BigDecimal variacion = new BigDecimal(rootNode.path("change").asText("0"));
                BigDecimal variacionPorcentual = new BigDecimal(rootNode.path("percent_change").asText("0"));
                long volumen = rootNode.path("volume").asLong(0);
                BigDecimal maximoDia = new BigDecimal(rootNode.path("high").asText("0"));
                BigDecimal minimoDia = new BigDecimal(rootNode.path("low").asText("0"));
                String nombre = rootNode.path("name").asText(ticker);

                ActivoFinanciero activo = new ActivoFinanciero();
                activo.setTicker(ticker);
                activo.setNombre(nombre); 
                activo.setPrecioActual(precio.doubleValue());
                activo.setVariacionPrecio(variacion.doubleValue());
                activo.setVariacionPorcentual(variacionPorcentual.doubleValue());
                activo.setVolumen(volumen);
                activo.setMaximoDiario(maximoDia.doubleValue());
                activo.setMinimoDiario(minimoDia.doubleValue());

                return activo;
            } else {
                throw new RuntimeException("El JSON no contiene los datos esperados. Ticker no válido: " + ticker);
            }
            
        } catch (JsonProcessingException e) {
            throw new RuntimeException("Error al procesar el formato JSON de la respuesta.", e);
        }
    }

    /**
     * Obtiene el historial semanal (últimos 7 días de mercado) para el activo.
     *
     * @param ticker El símbolo de la empresa (ej. "MSFT").
     * @return Un mapa donde la clave es la fecha (YYYY-MM-DD) y el valor es el precio de cierre.
     * @throws IOException Si ocurre un problema de red.
     * @throws RuntimeException Si se excede el límite o el formato es incorrecto.
     */
    public Map<String, BigDecimal> obtenerHistorialSemanal(String ticker) throws IOException {
        String url = String.format("%s/time_series?symbol=%s&interval=1day&outputsize=7&apikey=%s", BASE_URL, ticker, API_KEY);
        Request request = new Request.Builder()
                .url(url)
                .addHeader("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64)")
                .build();

        try (Response response = httpClient.newCall(request).execute()) {
            if (!response.isSuccessful() || response.body() == null) {
                throw new IOException("Error HTTP: " + response.code());
            }

            String jsonResponse = response.body().string();
            
            
            JsonNode rootNode = objectMapper.readTree(jsonResponse);

            validarRespuesta(rootNode);

            JsonNode valuesNode = rootNode.path("values");
            if (valuesNode.isMissingNode() || !valuesNode.isArray()) {
                throw new RuntimeException("No se encontró el arreglo 'values' en la respuesta para " + ticker);
            }

            // Usamos LinkedHashMap para mantener el orden de iteración original (fechas recientes primero)
            Map<String, BigDecimal> historial = new LinkedHashMap<>();
            int count = 0;
            for (JsonNode dayData : valuesNode) {
                if (count >= 7) break;
                String fecha = dayData.path("datetime").asText();
                BigDecimal precioCierre = new BigDecimal(dayData.path("close").asText("0"));
                historial.put(fecha, precioCierre);
                count++;
            }

            return historial;

        } catch (JsonProcessingException e) {
            throw new RuntimeException("Error al procesar el JSON del historial.", e);
        }
    }

    /**
     * Consulta a la API de Gemini para generar contenido basado en un prompt.
     */
    public String consultarGemini(String prompt) throws IOException {
        // 1. Endpoint del modelo Gemini Flash
    	String geminiUrl = "https://generativelanguage.googleapis.com/v1beta/models/gemini-flash-latest:generateContent";
        
        // 2. Construcción del JSON seguro con Jackson
        ObjectNode rootNode = objectMapper.createObjectNode();
        rootNode.putArray("contents")
                .addObject()
                .putArray("parts")
                .addObject()
                .put("text", prompt);

        String jsonPayload = objectMapper.writeValueAsString(rootNode);
        RequestBody body = RequestBody.create(jsonPayload, MediaType.parse("application/json; charset=utf-8"));
        
        // 3. Petición con la clave de Gemini en el header
        Request request = new Request.Builder()
                .url(geminiUrl)
                .addHeader("X-goog-api-key", GEMINI_API_KEY) 
                .addHeader("Content-Type", "application/json")
                .post(body)
                .build();
                
        // 4. Ejecución y lectura de respuesta
        try (Response response = httpClient.newCall(request).execute()) {
            if (!response.isSuccessful()) {
                String errorBody = response.body() != null ? response.body().string() : "Sin detalles";
                System.err.println("❌ ERROR DE GOOGLE: " + response.code() + " - " + errorBody);
                throw new IOException("Error HTTP Gemini: " + response.code() + " - " + errorBody);
            }
            
            String jsonResponse = response.body().string();
            JsonNode responseNode = objectMapper.readTree(jsonResponse);
            
            // Navegación segura por el JSON
            JsonNode candidates = responseNode.path("candidates");
            if (candidates.isArray() && candidates.size() > 0) {
                JsonNode firstCandidate = candidates.get(0);
                JsonNode parts = firstCandidate.path("content").path("parts");
                if (parts.isArray() && parts.size() > 0) {
                    return parts.get(0).path("text").asText("Respuesta vacía de la IA.");
                } else if (firstCandidate.has("finishReason")) {
                    return "La IA no pudo responder. Motivo (Google Safety): " + firstCandidate.get("finishReason").asText();
                }
            } else if (responseNode.has("promptFeedback")) {
                 return "La consulta fue bloqueada por filtros de seguridad de Google.";
            }
            
            return "No se recibió una respuesta válida de la IA.";
        }
    }

    /**
     * Verifica que el JSON devuelto no contenga errores estándar de Twelve Data 
     * como límite de llamadas o inputs inválidos.
     *
     * @param rootNode El nodo raíz del JSON parseado.
     * @throws ApiLimitException Si se excede el límite de peticiones.
     * @throws RuntimeException Si se detecta otro error en la respuesta.
     */
    private void validarRespuesta(JsonNode rootNode) {
        if (rootNode.has("status") && "error".equalsIgnoreCase(rootNode.path("status").asText())) {
            int code = rootNode.path("code").asInt();
            String message = rootNode.path("message").asText("Error desconocido en Twelve Data");
            if (code == 429) {
                throw new ApiLimitException("Límite de API Excedido (Twelve Data). " + message);
            } else {
                throw new RuntimeException("Error en la solicitud a Twelve Data: " + message);
            }
        }
    }
}
