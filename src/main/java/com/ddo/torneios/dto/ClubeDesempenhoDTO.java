package com.ddo.torneios.dto;

public record ClubeDesempenhoDTO(
        String clubeId, String nome, String imagem,
        int jogos, int vitorias, int empates, int derrotas,
        int golsPro, int golsContra, int saldoGols,
        double aproveitamento) {}