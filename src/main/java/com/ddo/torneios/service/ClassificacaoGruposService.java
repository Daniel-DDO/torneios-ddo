package com.ddo.torneios.service;

import com.ddo.torneios.dto.*;
import com.ddo.torneios.model.*;
import com.ddo.torneios.repository.*;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.ddo.torneios.repository.ParticipacaoFaseRepository.ParticipacaoGrupoProjection;

import java.util.*;

/**
 * Classificação da fase de grupos: cada grupo tem a sua própria tabela, com pontos somados
 * apenas nos jogos entre integrantes do mesmo grupo.
 *
 * Também expõe o ranking geral (melhores 1ºs, melhores 2ºs...) para alimentar o mata-mata.
 * Não depende do ClassificacaoService (evita dependência circular).
 */
@Service
@RequiredArgsConstructor
public class ClassificacaoGruposService {

    private final ParticipacaoFaseRepository participacaoRepository;
    private final PartidaRepository partidaRepository;
    private final JogadorClubeRepository jogadorClubeRepository;
    private final FaseTorneioRepository faseTorneioRepository;
    private final PunicaoRepository punicaoRepository;

    private static class Acumulador {
        String participacaoId;
        String grupo;
        String jogadorClubeId;
        String nomeJogador;
        String nomeClube;
        String imagemClube;
        int pontos, jogos, vitorias, empates, derrotas, golsPro, golsContra, amarelos, vermelhos;

        int saldo() {
            return golsPro - golsContra;
        }
    }

    private record Jogo(String mandanteId, String visitanteId, int golsMandante, int golsVisitante) {
    }

    /**
     * Classificação por grupo (mapa ordenado pela letra do grupo). Cálculo puro, sem gravar nada.
     */
    @Transactional(readOnly = true)
    public Map<String, List<LinhaClassificacaoGrupoDTO>> calcularPorGrupo(FaseTorneio fase) {
        String faseId = fase.getId();

        Map<String, ParticipacaoGrupoProjection> grupoPorJogadorClube = new HashMap<>();
        for (ParticipacaoGrupoProjection g : participacaoRepository.buscarGruposPorFase(faseId)) {
            if (g.getGrupo() != null && !g.getGrupo().isBlank()) {
                grupoPorJogadorClube.put(g.getJogadorClubeId(), g);
            }
        }
        if (grupoPorJogadorClube.isEmpty()) return new TreeMap<>();

        Map<String, Acumulador> mapa = new HashMap<>();
        for (ParticipacaoClassificacaoProjection part : participacaoRepository.buscarDadosClassificacao(faseId)) {
            ParticipacaoGrupoProjection g = grupoPorJogadorClube.get(part.jogadorClubeId());
            if (g == null) continue;

            Acumulador acc = new Acumulador();
            acc.participacaoId = g.getId();
            acc.grupo = g.getGrupo();
            acc.jogadorClubeId = part.jogadorClubeId();
            acc.nomeJogador = part.nomeJogador();
            acc.nomeClube = part.nomeClube();
            acc.imagemClube = part.imagemClube();
            mapa.put(part.jogadorClubeId(), acc);
        }

        List<Jogo> jogos = new ArrayList<>();
        for (PartidaClassificacaoProjection p : partidaRepository.buscarDadosClassificacao(fase)) {
            Acumulador m = resolver(mapa, p.mandanteId());
            Acumulador v = resolver(mapa, p.visitanteId());
            if (m == null || v == null || !m.grupo.equals(v.grupo)) continue;

            acumular(m, v, p, jogos);
        }

        for (PunicaoRepository.PunicaoJogadorClubeProjection punicao : punicaoRepository.buscarPunicoesPorFase(faseId)) {
            Acumulador acc = mapa.get(punicao.getJogadorClubeId());
            if (acc != null) {
                acc.pontos = acc.pontos + punicao.getPontos();
            }
        }

        Map<String, List<Acumulador>> porGrupo = new TreeMap<>();
        for (Acumulador acc : mapa.values()) {
            porGrupo.computeIfAbsent(acc.grupo, k -> new ArrayList<>()).add(acc);
        }

        FaseTorneio faseComZonas = faseTorneioRepository.buscarComZonas(faseId).orElse(fase);
        List<ZonaFase> zonas = faseComZonas.getZonas() != null ? faseComZonas.getZonas() : List.of();

        Comparator<Acumulador> criterio = (a, b) -> {
            if (a.pontos != b.pontos) return Integer.compare(b.pontos, a.pontos);
            if (a.saldo() != b.saldo()) return Integer.compare(b.saldo(), a.saldo());
            if (a.vitorias != b.vitorias) return Integer.compare(b.vitorias, a.vitorias);
            if (a.golsPro != b.golsPro) return Integer.compare(b.golsPro, a.golsPro);
            if (a.golsContra != b.golsContra) return Integer.compare(a.golsContra, b.golsContra);
            if (a.amarelos != b.amarelos) return Integer.compare(a.amarelos, b.amarelos);
            if (a.vermelhos != b.vermelhos) return Integer.compare(a.vermelhos, b.vermelhos);
            int confronto = confrontoDireto(a, b, jogos);
            if (confronto != 0) return confronto;
            return Objects.toString(a.nomeJogador, "").compareToIgnoreCase(Objects.toString(b.nomeJogador, ""));
        };

        Map<String, List<LinhaClassificacaoGrupoDTO>> resultado = new TreeMap<>();
        porGrupo.forEach((nomeGrupo, lista) -> {
            lista.sort(criterio);

            List<LinhaClassificacaoGrupoDTO> linhas = new ArrayList<>();
            for (int i = 0; i < lista.size(); i++) {
                int pos = i + 1;
                Acumulador acc = lista.get(i);

                ZonaFase zona = zonas.stream()
                        .filter(z -> pos >= z.getPosicaoDe() && pos <= z.getPosicaoAte())
                        .findFirst().orElse(null);

                double aproveitamento = acc.jogos > 0 ? acc.pontos / (3.0 * acc.jogos) : 0.0;

                linhas.add(new LinhaClassificacaoGrupoDTO(
                        acc.participacaoId, acc.jogadorClubeId, nomeGrupo, pos, null,
                        acc.nomeJogador, acc.nomeClube, acc.imagemClube,
                        acc.pontos, acc.jogos, acc.vitorias, acc.empates, acc.derrotas,
                        acc.golsPro, acc.golsContra, acc.saldo(), aproveitamento,
                        zona != null ? zona.getNome() : "",
                        zona != null ? zona.getCorHex() : "#FFFFFF"
                ));
            }
            resultado.put(nomeGrupo, linhas);
        });

        return resultado;
    }

    /**
     * Linhas planas (grupo A por posição, depois grupo B...) no formato já usado pelo
     * ClassificacaoService / WebSocket. A posição é a posição DENTRO do grupo.
     */
    @Transactional(readOnly = true)
    public List<LinhaClassificacaoDTO> calcularLinhasPlanas(FaseTorneio fase) {
        List<LinhaClassificacaoDTO> planas = new ArrayList<>();
        for (List<LinhaClassificacaoGrupoDTO> linhas : calcularPorGrupo(fase).values()) {
            for (LinhaClassificacaoGrupoDTO l : linhas) {
                planas.add(new LinhaClassificacaoDTO(
                        l.participacaoId(), l.posicaoGrupo(), l.jogadorClubeId(),
                        l.nomeJogador(), l.nomeClube(), l.imagemClube(),
                        l.pontos(), l.jogos(), l.vitorias(), l.empates(), l.derrotas(),
                        l.golsPro(), l.golsContra(), l.saldoGols(),
                        l.zonaNome(), l.zonaCor()));
            }
        }
        return planas;
    }

    /**
     * Ranking geral dos classificados dos grupos, do melhor para o pior:
     * 1) posição no grupo (todos os 1ºs antes dos 2ºs...);
     * 2) aproveitamento (pontos / pontos disputados) — justo quando há grupos de 3 e de 4;
     * 3) saldo por jogo, 4) gols pró por jogo, 5) nome.
     *
     * @param classificadosPorGrupo quantos de cada grupo entram (<= 0 = todos)
     */
    @Transactional(readOnly = true)
    public List<LinhaClassificacaoGrupoDTO> rankingGeral(FaseTorneio fase, int classificadosPorGrupo) {
        Comparator<LinhaClassificacaoGrupoDTO> criterio = Comparator
                .comparingInt(LinhaClassificacaoGrupoDTO::posicaoGrupo)
                .thenComparing(Comparator.comparingDouble(LinhaClassificacaoGrupoDTO::aproveitamento).reversed())
                .thenComparing(Comparator.comparingDouble(LinhaClassificacaoGrupoDTO::saldoPorJogo).reversed())
                .thenComparing(Comparator.comparingDouble(LinhaClassificacaoGrupoDTO::golsProPorJogo).reversed())
                .thenComparing(l -> Objects.toString(l.nomeJogador(), ""), String.CASE_INSENSITIVE_ORDER);

        List<LinhaClassificacaoGrupoDTO> candidatos = new ArrayList<>();
        for (List<LinhaClassificacaoGrupoDTO> linhas : calcularPorGrupo(fase).values()) {
            for (LinhaClassificacaoGrupoDTO l : linhas) {
                if (classificadosPorGrupo <= 0 || l.posicaoGrupo() <= classificadosPorGrupo) {
                    candidatos.add(l);
                }
            }
        }
        candidatos.sort(criterio);

        List<LinhaClassificacaoGrupoDTO> ranking = new ArrayList<>();
        for (int i = 0; i < candidatos.size(); i++) {
            ranking.add(candidatos.get(i).comPosicaoGeral(i + 1));
        }
        return ranking;
    }

    // ---- internos ----

    private Acumulador resolver(Map<String, Acumulador> mapa, String jogadorClubeId) {
        if (jogadorClubeId == null) return null;

        Acumulador direto = mapa.get(jogadorClubeId);
        if (direto != null) return direto;

        return jogadorClubeRepository.buscarIdSubstituto(jogadorClubeId)
                .map(mapa::get)
                .orElse(null);
    }

    private void acumular(Acumulador m, Acumulador v, PartidaClassificacaoProjection p, List<Jogo> jogos) {
        int gM = p.golsMandante() != null ? p.golsMandante() : 0;
        int gV = p.golsVisitante() != null ? p.golsVisitante() : 0;

        jogos.add(new Jogo(m.jogadorClubeId, v.jogadorClubeId, gM, gV));

        m.jogos++;
        v.jogos++;

        m.golsPro += gM;
        m.golsContra += gV;
        v.golsPro += gV;
        v.golsContra += gM;

        m.amarelos += p.cartoesAmarelosMandante() != null ? p.cartoesAmarelosMandante() : 0;
        m.vermelhos += p.cartoesVermelhosMandante() != null ? p.cartoesVermelhosMandante() : 0;
        v.amarelos += p.cartoesAmarelosVisitante() != null ? p.cartoesAmarelosVisitante() : 0;
        v.vermelhos += p.cartoesVermelhosVisitante() != null ? p.cartoesVermelhosVisitante() : 0;

        if (gM > gV) {
            m.pontos += 3;
            m.vitorias++;
            v.derrotas++;
        } else if (gV > gM) {
            v.pontos += 3;
            v.vitorias++;
            m.derrotas++;
        } else {
            m.pontos += 1;
            v.pontos += 1;
            m.empates++;
            v.empates++;
        }
    }

    /** Negativo = "a" fica à frente de "b" (mesma convenção do ClassificacaoService). */
    private int confrontoDireto(Acumulador a, Acumulador b, List<Jogo> jogos) {
        int pontosA = 0;
        int pontosB = 0;

        for (Jogo j : jogos) {
            boolean aMandante = j.mandanteId().equals(a.jogadorClubeId) && j.visitanteId().equals(b.jogadorClubeId);
            boolean bMandante = j.mandanteId().equals(b.jogadorClubeId) && j.visitanteId().equals(a.jogadorClubeId);
            if (!aMandante && !bMandante) continue;

            if (j.golsMandante() > j.golsVisitante()) {
                if (aMandante) pontosA += 3; else pontosB += 3;
            } else if (j.golsVisitante() > j.golsMandante()) {
                if (aMandante) pontosB += 3; else pontosA += 3;
            } else {
                pontosA += 1;
                pontosB += 1;
            }
        }
        return pontosB - pontosA;
    }
}
