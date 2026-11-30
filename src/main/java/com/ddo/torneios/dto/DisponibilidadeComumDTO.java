package com.ddo.torneios.dto;

import java.util.List;

public record DisponibilidadeComumDTO(
        boolean jogador1Informou,
        boolean jogador2Informou,
        int totalMinutos,
        List<JanelaComumDTO> janelas) {}