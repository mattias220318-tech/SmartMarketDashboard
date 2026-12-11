package com.mattias.market.service;

import com.mattias.market.model.ActivoFinanciero;
import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.LinkedHashMap;
import java.util.Map;

public class DatabaseManager {
    
    private static final String URL = "jdbc:sqlite:mercado.db";

    /**
     * Conecta a la base de datos y crea/recrea la tabla 'favoritos' si es antigua.
     */
    public static void initializeDatabase() {
        try (Connection conn = DriverManager.getConnection(URL);
             Statement stmt = conn.createStatement()) {
            
            String sqlFavoritos = "CREATE TABLE IF NOT EXISTS favoritos ("
                       + " id INTEGER PRIMARY KEY AUTOINCREMENT,"
                       + " ticker TEXT UNIQUE,"
                       + " nombre TEXT,"
                       + " precio REAL,"
                       + " variacion REAL,"
                       + " maximo REAL,"
                       + " minimo REAL,"
                       + " volumen BIGINT,"
                       + " ultima_consulta TEXT,"
                       + " ruta_logo TEXT"
                       + ");";
            
            String sqlHistorial = "CREATE TABLE IF NOT EXISTS historial_precios ("
                       + " id INTEGER PRIMARY KEY AUTOINCREMENT,"
                       + " ticker TEXT,"
                       + " fecha TEXT,"
                       + " precio_cierre REAL"
                       + ");";
            
            stmt.execute(sqlFavoritos);
            stmt.execute(sqlHistorial);
            
            // Asegurar que la columna ruta_logo exista en bases de datos antiguas
            try {
                stmt.execute("ALTER TABLE favoritos ADD COLUMN ruta_logo TEXT;");
            } catch (SQLException ignore) {
                // Si la columna ya existe, SQLite lanzará una excepción que podemos ignorar de forma segura.
            }
            
            System.out.println("Base de datos y tablas inicializadas correctamente.");
            
        } catch (SQLException e) {
            System.err.println("Error al inicializar SQLite: " + e.getMessage());
        }
    }

    public static Connection getConnection() throws SQLException {
        return DriverManager.getConnection(URL);
    }

    public static ActivoFinanciero getActivoCache(String ticker, String fechaHoy) {
        String sql = "SELECT * FROM favoritos WHERE ticker = ? AND ultima_consulta = ?";
        try (Connection conn = getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql)) {
            
            pstmt.setString(1, ticker);
            pstmt.setString(2, fechaHoy);
            ResultSet rs = pstmt.executeQuery();
            
            if (rs.next()) {
                ActivoFinanciero activo = new ActivoFinanciero();
                activo.setTicker(rs.getString("ticker"));
                activo.setNombre(rs.getString("nombre")); 
                activo.setPrecioActual(rs.getDouble("precio"));
                activo.setVariacionPrecio(rs.getDouble("variacion"));
                // Asignamos variación porcentual aproximada si no está en schema
                activo.setVariacionPorcentual(0.0); 
                activo.setVolumen(rs.getLong("volumen"));
                activo.setMaximoDiario(rs.getDouble("maximo"));
                activo.setMinimoDiario(rs.getDouble("minimo"));
                return activo;
            }
        } catch (SQLException e) {
            System.err.println("Error leyendo la caché: " + e.getMessage());
        }
        return null;
    }

    public static void saveActivoCache(ActivoFinanciero activo, String fechaHoy) {
        String sql = "INSERT INTO favoritos (ticker, nombre, precio, variacion, maximo, minimo, volumen, ultima_consulta) "
                   + "VALUES (?, ?, ?, ?, ?, ?, ?, ?) "
                   + "ON CONFLICT(ticker) DO UPDATE SET "
                   + "nombre=excluded.nombre, precio=excluded.precio, variacion=excluded.variacion, "
                   + "maximo=excluded.maximo, minimo=excluded.minimo, volumen=excluded.volumen, ultima_consulta=excluded.ultima_consulta;";
        try (Connection conn = getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql)) {
            
            pstmt.setString(1, activo.getTicker());
            pstmt.setString(2, activo.getNombre());
            pstmt.setDouble(3, activo.getPrecioActual());
            pstmt.setDouble(4, activo.getVariacionPrecio());
            pstmt.setDouble(5, activo.getMaximoDiario());
            pstmt.setDouble(6, activo.getMinimoDiario());
            pstmt.setLong(7, activo.getVolumen());
            pstmt.setString(8, fechaHoy);
            
            pstmt.executeUpdate();
        } catch (SQLException e) {
            System.err.println("Error guardando la caché: " + e.getMessage());
        }
    }

    public static void saveHistorial(String ticker, Map<String, BigDecimal> datos) {
        String deleteSql = "DELETE FROM historial_precios WHERE ticker = ?";
        String insertSql = "INSERT INTO historial_precios (ticker, fecha, precio_cierre) VALUES (?, ?, ?)";
        
        try (Connection conn = getConnection()) {
            conn.setAutoCommit(false);
            try (PreparedStatement pstmtDel = conn.prepareStatement(deleteSql)) {
                pstmtDel.setString(1, ticker);
                pstmtDel.executeUpdate();
            }
            
            try (PreparedStatement pstmtIns = conn.prepareStatement(insertSql)) {
                for (Map.Entry<String, BigDecimal> entry : datos.entrySet()) {
                    pstmtIns.setString(1, ticker);
                    pstmtIns.setString(2, entry.getKey());
                    pstmtIns.setDouble(3, entry.getValue().doubleValue());
                    pstmtIns.addBatch();
                }
                pstmtIns.executeBatch();
            }
            conn.commit();
        } catch (SQLException e) {
            System.err.println("Error guardando historial: " + e.getMessage());
        }
    }

    public static Map<String, BigDecimal> getHistorial(String ticker) {
        String sql = "SELECT fecha, precio_cierre FROM historial_precios WHERE ticker = ? ORDER BY fecha DESC";
        Map<String, BigDecimal> historial = new LinkedHashMap<>();
        
        try (Connection conn = getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql)) {
            
            pstmt.setString(1, ticker);
            ResultSet rs = pstmt.executeQuery();
            
            while (rs.next()) {
                String fecha = rs.getString("fecha");
                BigDecimal precio = BigDecimal.valueOf(rs.getDouble("precio_cierre"));
                historial.put(fecha, precio);
            }
        } catch (SQLException e) {
            System.err.println("Error leyendo historial: " + e.getMessage());
        }
        return historial.isEmpty() ? null : historial;
    }
}