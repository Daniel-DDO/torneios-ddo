package com.ddo.torneios.dto;

public record DisponibilidadeProjecaoDTO(
        String jogadorId, java.time.DayOfWeek diaSemana,
        java.time.LocalTime horaInicio, java.time.LocalTime horaFim) {}