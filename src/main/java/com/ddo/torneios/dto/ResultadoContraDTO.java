package com.ddo.torneios.dto;

public record ResultadoContraDTO(
        int jogos, int vitorias, int empates, int derrotas,
        int golsPro, int golsContra, double aproveitamento) {}