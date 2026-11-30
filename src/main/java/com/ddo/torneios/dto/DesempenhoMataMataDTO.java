package com.ddo.torneios.dto;

public record DesempenhoMataMataDTO(
        boolean jogouMataMata,
        DesempenhoFaseDTO mataMata,
        DesempenhoFaseDTO demaisFases,
        int decisoesPenaltis,
        int vitoriasPenaltis) {}