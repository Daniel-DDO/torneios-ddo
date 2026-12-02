package com.ddo.torneios.service.gerador;

import com.ddo.torneios.model.*;
import org.springframework.stereotype.Component;

import java.util.*;

/**
 * Gera as partidas da fase de grupos.
 *
 * Os grupos NÃO são sorteados aqui: eles são definidos antes (sorteio ou manual) pelo
 * FaseGruposService, que grava a letra do grupo em ParticipacaoFase.grupo.
 * A Partida não guarda grupo: ele é derivado dos participantes (ParticipacaoFase.grupo).
 *
 * Retorna uma lista de Rodada (como a liga): a "Rodada 1" reúne os jogos da rodada 1 de todos os grupos.
 *
 * - Grupos de 3 ou 4 jogadores (grupo de 3 usa "folga" no método do círculo).
 * - fase.temJogoVolta = true  -> ida e volta; false -> jogo único.
 *
 * ATENÇÃO: usa Rodada.setFase / setNumero / setPartidas. Se os nomes forem outros na sua
 * entidade Rodada, ajuste apenas o método novaRodada().
 */
@Component
public class GeradorFaseGruposStrategy implements GeradorPartidasStrategy<Rodada> {

    public static final int TAMANHO_MINIMO_GRUPO = 3;
    public static final int TAMANHO_MAXIMO_GRUPO = 4;

    @Override
    public List<Rodada> gerar(FaseTorneio fase, List<ParticipacaoFase> participantes) {
        Map<String, List<ParticipacaoFase>> grupos = agruparPorGrupoConfigurado(participantes);
        boolean idaEVolta = Boolean.TRUE.equals(fase.getTemJogoVolta());

        Map<Integer, Rodada> rodadas = new TreeMap<>();
        grupos.forEach((nomeGrupo, jogadores) ->
                gerarTodosContraTodos(fase, nomeGrupo, jogadores, idaEVolta, rodadas));

        return new ArrayList<>(rodadas.values());
    }

    private Map<String, List<ParticipacaoFase>> agruparPorGrupoConfigurado(List<ParticipacaoFase> participantes) {
        Map<String, List<ParticipacaoFase>> grupos = new TreeMap<>();
        int semGrupo = 0;

        for (ParticipacaoFase p : participantes) {
            String grupo = p.getGrupo();
            if (grupo == null || grupo.isBlank()) {
                semGrupo++;
                continue;
            }
            grupos.computeIfAbsent(grupo.trim().toUpperCase(), k -> new ArrayList<>()).add(p);
        }

        if (grupos.isEmpty()) {
            throw new IllegalStateException(
                    "Os grupos ainda não foram definidos. Faça o sorteio ou a divisão manual antes de gerar as partidas.");
        }
        if (semGrupo > 0) {
            throw new IllegalStateException(String.format(
                    "%d participante(s) estão sem grupo. Refaça a divisão dos grupos antes de gerar as partidas.", semGrupo));
        }

        grupos.forEach((nome, lista) -> {
            if (lista.size() < TAMANHO_MINIMO_GRUPO || lista.size() > TAMANHO_MAXIMO_GRUPO) {
                throw new IllegalStateException(String.format(
                        "O grupo %s tem %d jogadores. Cada grupo deve ter de %d a %d jogadores.",
                        nome, lista.size(), TAMANHO_MINIMO_GRUPO, TAMANHO_MAXIMO_GRUPO));
            }
        });

        return grupos;
    }

    /**
     * Método do círculo (Berger). Se o número de jogadores for ímpar, entra uma "folga" (null)
     * e o jogador que enfrentaria a folga descansa na rodada.
     */
    private void gerarTodosContraTodos(FaseTorneio fase, String nomeGrupo,
                                       List<ParticipacaoFase> jogadores, boolean idaEVolta,
                                       Map<Integer, Rodada> rodadas) {
        List<ParticipacaoFase> roleta = new ArrayList<>(jogadores);
        if (roleta.size() % 2 != 0) {
            roleta.add(null);
        }

        int n = roleta.size();
        int rodadasDeUmTurno = n - 1;
        int jogosPorRodada = n / 2;

        for (int r = 0; r < rodadasDeUmTurno; r++) {
            int numeroIda = r + 1;
            int numeroVolta = numeroIda + rodadasDeUmTurno;

            for (int i = 0; i < jogosPorRodada; i++) {
                ParticipacaoFase a = roleta.get(i);
                ParticipacaoFase b = roleta.get(n - 1 - i);

                if (a == null || b == null) continue; // folga

                // alterna o mando para equilibrar casa/fora ao longo das rodadas
                boolean aMandante = (i == 0) ? (r % 2 == 0) : ((r + i) % 2 == 0);

                ParticipacaoFase mandante = aMandante ? a : b;
                ParticipacaoFase visitante = aMandante ? b : a;

                adicionar(rodadas, fase, numeroIda, criarPartida(fase, nomeGrupo, numeroIda, mandante, visitante));

                if (idaEVolta) {
                    adicionar(rodadas, fase, numeroVolta, criarPartida(fase, nomeGrupo, numeroVolta, visitante, mandante));
                }
            }

            // fixa o primeiro e gira os demais
            ParticipacaoFase ultimo = roleta.remove(n - 1);
            roleta.add(1, ultimo);
        }
    }

    private void adicionar(Map<Integer, Rodada> rodadas, FaseTorneio fase, int numero, Partida partida) {
        Rodada rodada = rodadas.computeIfAbsent(numero, k -> novaRodada(fase, k));
        partida.setRodada(rodada);
        rodada.getPartidas().add(partida);
    }

    private Rodada novaRodada(FaseTorneio fase, int numero) {
        Rodada rodada = new Rodada();
        rodada.setFase(fase);
        rodada.setNumero(numero);
        rodada.setPartidas(new ArrayList<>());
        return rodada;
    }

    private Partida criarPartida(FaseTorneio fase, String nomeGrupo, int numeroRodada,
                                 ParticipacaoFase mandante, ParticipacaoFase visitante) {
        Partida p = new Partida();
        p.setFase(fase);
        p.setRealizada(false);
        p.setWo(false);
        p.setTipoPartida(TipoPartida.FASE_DE_GRUPOS);
        p.setMandante(mandante.getJogadorClube());
        p.setVisitante(visitante.getJogadorClube());
        p.setLogEventos("Grupo " + nomeGrupo + " - Rodada " + numeroRodada);
        return p;
    }
}