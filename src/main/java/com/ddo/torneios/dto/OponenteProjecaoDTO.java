package com.ddo.torneios.dto;

public record OponenteProjecaoDTO(
        String adversarioId, String nome, String imagem,
        Long jogos, Long vitorias, Long empates, Long derrotas,
        Long golsPro, Long golsContra) {}