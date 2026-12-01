package co.edu.uts.streamnova.dao;

/** Fila del reporte de ventas (HU-20). */
public record VentaPorPlan(String servicio, String plan, Long ordenes, Long totalCop) { }
