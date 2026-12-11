package com.mattias.market.model;

import java.io.Serializable;
import java.util.Objects;

/**
 * Representa un activo financiero en el mercado de valores (Stock).
 * Contiene la información fundamental, precios actuales, y métricas de rendimiento.
 * Implementa {@link Serializable} para permitir la persistencia del estado si es necesario.
 */
public class ActivoFinanciero implements Serializable {

    private static final long serialVersionUID = 1L;

    private String ticker;
    private String nombre;
    private double precioActual;
    private double variacionPrecio;
    private double variacionPorcentual;
    private long volumen;
    private boolean esFavorito;
    private double rendimientoAnualPromedio;
    
    // Nuevos campos agregados para soportar el parsing completo de la API
    private double maximoDiario;
    private double minimoDiario;

    public ActivoFinanciero() {
    }

    public ActivoFinanciero(String ticker, String nombre, double precioActual, double variacionPrecio,
                            double variacionPorcentual, long volumen, boolean esFavorito, double rendimientoAnualPromedio) {
        this.ticker = ticker;
        this.nombre = nombre;
        setPrecioActual(precioActual);
        this.variacionPrecio = variacionPrecio;
        this.variacionPorcentual = variacionPorcentual;
        setVolumen(volumen);
        this.esFavorito = esFavorito;
        this.rendimientoAnualPromedio = rendimientoAnualPromedio;
    }

    public String getTicker() { return ticker; }
    public void setTicker(String ticker) { this.ticker = ticker; }
    
    public String getNombre() { return nombre; }
    public void setNombre(String nombre) { this.nombre = nombre; }
    
    public double getPrecioActual() { return precioActual; }
    public void setPrecioActual(double precioActual) {
        if (precioActual < 0) throw new IllegalArgumentException("El precio actual no puede ser negativo.");
        this.precioActual = precioActual;
    }
    
    public double getVariacionPrecio() { return variacionPrecio; }
    public void setVariacionPrecio(double variacionPrecio) { this.variacionPrecio = variacionPrecio; }
    
    public double getVariacionPorcentual() { return variacionPorcentual; }
    public void setVariacionPorcentual(double variacionPorcentual) { this.variacionPorcentual = variacionPorcentual; }
    
    public long getVolumen() { return volumen; }
    public void setVolumen(long volumen) {
        if (volumen < 0) throw new IllegalArgumentException("El volumen no puede ser negativo.");
        this.volumen = volumen;
    }
    
    public boolean isEsFavorito() { return esFavorito; }
    public void setEsFavorito(boolean esFavorito) { this.esFavorito = esFavorito; }
    
    public double getRendimientoAnualPromedio() { return rendimientoAnualPromedio; }
    public void setRendimientoAnualPromedio(double rendimientoAnualPromedio) { this.rendimientoAnualPromedio = rendimientoAnualPromedio; }

    public double getMaximoDiario() { return maximoDiario; }
    public void setMaximoDiario(double maximoDiario) { this.maximoDiario = maximoDiario; }

    public double getMinimoDiario() { return minimoDiario; }
    public void setMinimoDiario(double minimoDiario) { this.minimoDiario = minimoDiario; }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        ActivoFinanciero that = (ActivoFinanciero) o;
        return Objects.equals(ticker, that.ticker);
    }

    @Override
    public int hashCode() {
        return Objects.hash(ticker);
    }

    @Override
    public String toString() {
        return String.format("ActivoFinanciero{ticker='%s', precioActual=%.2f, variacion=%.2f (%.2f%%), vol=%d, max=%.2f, min=%.2f}",
                ticker, precioActual, variacionPrecio, variacionPorcentual, volumen, maximoDiario, minimoDiario);
    }
}