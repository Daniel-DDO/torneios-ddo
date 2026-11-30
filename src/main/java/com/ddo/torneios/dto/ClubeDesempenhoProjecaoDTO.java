package com.ddo.torneios.dto;

public record ClubeDesempenhoProjecaoDTO(
        String clubeId, String nome, String imagem,
        Long jogos, Long vitorias, Long empates, Long derrotas,
        Long golsPro, Long golsContra) {}