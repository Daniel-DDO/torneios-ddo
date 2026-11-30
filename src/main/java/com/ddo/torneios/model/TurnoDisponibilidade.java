package com.ddo.torneios.model;

import lombok.Getter;

/**
 * Turnos do dia (horário de Brasília). A ordem importa: a posição (ordinal)
 * define o bit do turno dentro do bloco do dia na máscara.
 */
@Getter
public enum TurnoDisponibilidade {
    MADRUGADA("Madrugada", "0h às 5h59", false, 0, 360),
    MANHA("Manhã", "6h às 11h59", true, 360, 720),
    TARDE("Tarde", "12h às 17h59", true, 720, 1080),
    NOITE("Noite", "18h às 23h59", true, 1080, 1440);

    private final String rotulo;
    private final String faixa;
    private final boolean contaParaMinimo;
    private final int inicioMinutos;
    private final int fimMinutos;

    TurnoDisponibilidade(String rotulo, String faixa, boolean contaParaMinimo,
                         int inicioMinutos, int fimMinutos) {
        this.rotulo = rotulo;
        this.faixa = faixa;
        this.contaParaMinimo = contaParaMinimo;
        this.inicioMinutos = inicioMinutos;
        this.fimMinutos = fimMinutos;
    }
}
