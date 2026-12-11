package com.mattias.market.service;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * Servicio encargado de realizar proyecciones financieras complejas para inversiones en bolsa.
 * Utiliza BigDecimal para garantizar la precisión necesaria en cálculos monetarios, 
 * mitigando los errores de coma flotante de tipos primitivos como double.
 */
public class CalculadoraInversion {

    /** Escala estándar bancaria para evitar truncamientos prematuros durante el cálculo. */
    private static final int PRECISION_CALCULO = 10;
    
    /** Escala final para presentar los resultados como moneda (2 decimales). */
    private static final int PRECISION_MONEDA = 2;

    /**
     * Calcula la proyección financiera (Valor Futuro) de una inversión.
     * Toma en cuenta tanto el capital inicial como los aportes mensuales continuos 
     * mediante la fórmula de interés compuesto periódico.
     *
     * <p>Fórmula: FV = P(1+r/n)^(nt) + PMT × {[(1+r/n)^(nt) - 1] / (r/n)}
     *
     * @param inversionInicial El capital inicial invertido (debe ser mayor o igual a 0).
     * @param aporteMensual    El flujo de efectivo recurrente añadido cada mes.
     * @param tasaAnual        La tasa de interés nominal anual (ej. 0.08 para 8%).
     * @param años             El periodo total de la inversión expresado en años.
     * @return El capital final proyectado, redondeado a 2 decimales ({@link RoundingMode#HALF_EVEN}).
     * @throws IllegalArgumentException Si algún monto inicial o los años son menores a cero.
     */
    public static BigDecimal calcularProyeccion(double inversionInicial, double aporteMensual, double tasaAnual, int años) {
        if (inversionInicial < 0 || aporteMensual < 0 || años < 0) {
            throw new IllegalArgumentException("Inversión inicial, aportes y años no pueden ser negativos.");
        }

        BigDecimal pInicial = BigDecimal.valueOf(inversionInicial);
        BigDecimal pmt = BigDecimal.valueOf(aporteMensual);
        BigDecimal rAnual = BigDecimal.valueOf(tasaAnual);
        
        // Número de capitalizaciones por año (12 porque el aporte es mensual).
        int nPeriodosAnio = 12;
        int nTotalPeriodos = nPeriodosAnio * años;

        // Si la tasa o los años son 0, simplemente retornamos (inversion inicial + total aportes)
        if (rAnual.compareTo(BigDecimal.ZERO) == 0 || nTotalPeriodos == 0) {
            BigDecimal aportesTotales = pmt.multiply(BigDecimal.valueOf(nTotalPeriodos));
            return pInicial.add(aportesTotales).setScale(PRECISION_MONEDA, RoundingMode.HALF_EVEN);
        }

        // Tasa por periodo: r/n
        BigDecimal rMensual = rAnual.divide(BigDecimal.valueOf(nPeriodosAnio), PRECISION_CALCULO, RoundingMode.HALF_EVEN);

        // Factor de capitalización: (1 + r/n)
        BigDecimal base = BigDecimal.ONE.add(rMensual);

        // Factor compuesto: (1 + r/n)^(nt)
        BigDecimal factorCompuesto = base.pow(nTotalPeriodos);

        // 1. Calcular el valor futuro del capital inicial
        // FV_inicial = P * (1 + r/n)^(nt)
        BigDecimal fvInicial = pInicial.multiply(factorCompuesto);

        // 2. Calcular el valor futuro de los aportes mensuales (Anualidad)
        // FV_aportes = PMT * [((1 + r/n)^(nt) - 1) / (r/n)]
        BigDecimal numeradorAportes = factorCompuesto.subtract(BigDecimal.ONE);
        BigDecimal factorAportes = numeradorAportes.divide(rMensual, PRECISION_CALCULO, RoundingMode.HALF_EVEN);
        BigDecimal fvAportes = pmt.multiply(factorAportes);

        // 3. Sumar ambos valores y redondear a formato moneda
        return fvInicial.add(fvAportes).setScale(PRECISION_MONEDA, RoundingMode.HALF_EVEN);
    }
}
