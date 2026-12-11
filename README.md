# Smart Market Dashboard

Aplicación de escritorio en **Java** que muestra datos de acciones de empresas en tiempo real e incluye un asistente con **IA (Gemini)** para interpretar esos datos en lenguaje sencillo.

## Funciones

- **Precios en tiempo real** de las acciones (precio, variación, volumen) usando la API de [Twelve Data](https://twelvedata.com).
- **Gráfico de los últimos 7 días** de cada acción.
- **Lista de seguimiento (watchlist)** con las empresas que el usuario quiere seguir, más un buscador con autocompletado.
- **Asistente de IA con Gemini**: el usuario hace preguntas sobre las acciones y recibe explicaciones fáciles de entender.
- **Calculadora de inversión**: proyecta cuánto crecería una inversión inicial con aportes mensuales a varios años.
- **Caché local con SQLite**: guarda los datos del día y el historial de precios para gastar menos llamadas a la API.

## Tecnologías

| Parte | Herramienta |
| --- | --- |
| Lenguaje | Java 21 |
| Interfaz gráfica | JavaFX 21 (FXML + CSS) |
| Peticiones HTTP | OkHttp |
| Lectura de JSON | Jackson |
| Base de datos | SQLite (sqlite-jdbc) |
| Datos de la bolsa | API de Twelve Data |
| Inteligencia artificial | API de Google Gemini |
| Proyecto | Maven, patrón MVC (model, view, controller, service) |

## Estructura

```
src/main/java/com/mattias/market/
├── application/   # Main y Launcher: arrancan la app
├── controller/    # DashboardController: lógica de la pantalla
├── model/         # ActivoFinanciero: datos de una acción
└── service/       # ApiService (Twelve Data y Gemini), DatabaseManager (SQLite), CalculadoraInversion
src/main/resources/com/mattias/market/view/
├── Dashboard.fxml # Diseño de la pantalla
├── styles.css     # Estilos
└── images/        # Logos de empresas
```

## Cómo ejecutarlo

1. Instala **Java 21** y **Maven**.
2. Consigue tus claves gratuitas:
   - Twelve Data: https://twelvedata.com
   - Google Gemini: https://aistudio.google.com/apikey
3. Configura las claves como variables de entorno (en Windows, PowerShell):

   ```powershell
   $env:TWELVE_DATA_API_KEY="tu_clave_de_twelve_data"
   $env:GEMINI_API_KEY="tu_clave_de_gemini"
   ```

4. Desde la carpeta del proyecto, ejecuta:

   ```powershell
   mvn javafx:run
   ```

> Las claves no están en el código: la app las lee de las variables de entorno para que no queden públicas.

## Autor

Mattias Carvajal, estudiante de Ingeniería en Ciencias de la Computación en la Universidad San Francisco de Quito (USFQ).
