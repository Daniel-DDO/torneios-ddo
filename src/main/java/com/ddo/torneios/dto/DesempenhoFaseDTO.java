package com.ddo.torneios.dto;

public record DesempenhoFaseDTO(
        int jogos, int vitorias, int empates, int derrotas,
        int golsPro, int golsContra, double aproveitamento) {}
