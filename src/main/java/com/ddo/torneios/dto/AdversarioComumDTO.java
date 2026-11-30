package com.ddo.torneios.dto;

public record AdversarioComumDTO(
        String adversarioId, String nome, String imagem,
        ResultadoContraDTO jogador1, ResultadoContraDTO jogador2,
        int jogosTotais) {}