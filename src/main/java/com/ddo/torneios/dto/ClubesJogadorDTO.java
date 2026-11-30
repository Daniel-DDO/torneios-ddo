package com.ddo.torneios.dto;

import java.util.List;

public record ClubesJogadorDTO(
        int totalClubesDistintos,
        int minimoJogosRendimento,
        List<ClubeDesempenhoDTO> maisUsados,
        List<ClubeDesempenhoDTO> melhoresRendimentos) {}
