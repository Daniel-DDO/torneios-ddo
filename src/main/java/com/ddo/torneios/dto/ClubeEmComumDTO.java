package com.ddo.torneios.dto;

public record ClubeEmComumDTO(
        String clubeId, String nome, String imagem,
        ClubeDesempenhoDTO jogador1, ClubeDesempenhoDTO jogador2) {}
