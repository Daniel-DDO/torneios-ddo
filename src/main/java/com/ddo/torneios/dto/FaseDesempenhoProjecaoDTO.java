package com.ddo.torneios.dto;

public record FaseDesempenhoProjecaoDTO(
        Object tipoTorneio,
        Long jogos, Long vitorias, Long empates, Long derrotas,
        Long golsPro, Long golsContra,
        Long decididasPenaltis, Long vitoriasPenaltis) {}