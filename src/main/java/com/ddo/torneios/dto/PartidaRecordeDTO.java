package com.ddo.torneios.dto;

import java.time.LocalDateTime;

public record PartidaRecordeDTO(
        String partidaId, LocalDateTime dataHora, String torneioNome,
        boolean jogadorMandante,
        String nomeMandante, String clubeMandante, String imagemClubeMandante, Integer golsMandante,
        String nomeVisitante, String clubeVisitante, String imagemClubeVisitante, Integer golsVisitante,
        int diferenca, boolean goleada) {}