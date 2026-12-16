package com.ddo.torneios.dto;

public record ClubeAgregadoDTO(
        String clubeId,
        String clubeNome,
        String clubeSigla,
        String clubeImagem,
        Long jogos,
        Long vitorias,
        Long empates,
        Long derrotas,
        Long golsPro,
        Long golsContra
) {}