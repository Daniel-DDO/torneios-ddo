package com.ddo.torneios.dto;

public record RecordesJogadorDTO(
        PartidaRecordeDTO maiorGoleadaAplicada,
        PartidaRecordeDTO maiorGoleadaSofrida,
        PartidaRecordeDTO partidaMaisGols) {}
