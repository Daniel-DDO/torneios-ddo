package com.ddo.torneios.dto;

import java.util.List;

public record ClubesComparacaoDTO(
        ClubesJogadorDTO jogador1,
        ClubesJogadorDTO jogador2,
        List<ClubeEmComumDTO> emComum) {}