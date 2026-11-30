package com.ddo.torneios.dto;

import java.util.List;

public record InsightsJogadorDTO(
        boolean possuiPartidas,
        int partidasConsideradas,
        SequenciasJogadorDTO sequencias,
        ClubesJogadorDTO clubes,
        RecordesJogadorDTO recordes) {

    public static InsightsJogadorDTO vazio(int minimoJogosRendimento) {
        SequenciaDTO zero = new SequenciaDTO(0, 0, false);
        return new InsightsJogadorDTO(
                false, 0,
                new SequenciasJogadorDTO(zero, zero, zero),
                new ClubesJogadorDTO(0, minimoJogosRendimento, List.of(), List.of()),
                new RecordesJogadorDTO(null, null, null));
    }
}