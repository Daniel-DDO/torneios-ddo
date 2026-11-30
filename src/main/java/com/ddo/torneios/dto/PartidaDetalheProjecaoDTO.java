package com.ddo.torneios.dto;

import java.time.LocalDateTime;

public record PartidaDetalheProjecaoDTO(
        String partidaId, LocalDateTime dataHora, String torneioNome,
        String jogadorMandanteId,
        String nomeMandante, String clubeMandante, String imagemClubeMandante, Integer golsMandante,
        String nomeVisitante, String clubeVisitante, String imagemClubeVisitante, Integer golsVisitante) {}