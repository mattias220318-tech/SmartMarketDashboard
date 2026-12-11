package com.mattias.market.service;

/**
 * Excepción personalizada para manejar los límites de peticiones de la API y
 * errores devueltos por el servidor (ej. "Note" o "Error Message" de Alpha Vantage).
 */
public class ApiLimitException extends RuntimeException {
    public ApiLimitException(String message) {
        super(message);
    }
}