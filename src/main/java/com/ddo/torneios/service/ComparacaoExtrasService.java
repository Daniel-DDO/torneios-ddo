package com.ddo.torneios.service;

import com.ddo.torneios.dto.*;
import com.ddo.torneios.exception.RegraNegocioException;
import com.ddo.torneios.model.DiaSemana;
import com.ddo.torneios.model.TurnoDisponibilidade;
import com.ddo.torneios.repository.DisponibilidadeJogadorRepository;
import com.ddo.torneios.repository.JogadorRepository;
import com.ddo.torneios.repository.PartidaRepository;
import com.ddo.torneios.util.DisponibilidadeMascara;
import jakarta.persistence.EntityNotFoundException;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalTime;
import java.util.*;
import java.util.stream.Collectors;

@Service
public class ComparacaoExtrasService {

    private static final int LIMITE_ADVERSARIOS_COMUNS = 8;
    private static final int MINUTOS_MINIMOS_JANELA = 30;
    private static final int FIM_DO_DIA = 24 * 60;

    @Autowired private JogadorRepository jogadorRepository;
    @Autowired private PartidaRepository partidaRepository;
    @Autowired private JogadorInsightsService insightsService;
    @Autowired private DisponibilidadeJogadorRepository disponibilidadeRepository;

    private record Agg(String nome, String imagem, int jogos, int v, int e, int d, int gp, int gc) {
        Agg somar(Agg o) {
            return new Agg(nome, imagem, jogos + o.jogos, v + o.v, e + o.e, d + o.d, gp + o.gp, gc + o.gc);
        }
    }

    @Transactional(readOnly = true)
    public ComparacaoExtrasDTO obterExtras(String id1, String id2) {
        if (id1.equals(id2)) {
            throw new RegraNegocioException("Escolha dois jogadores diferentes para comparar.");
        }
        if (!jogadorRepository.existsById(id1)) throw new EntityNotFoundException("Jogador não encontrado: " + id1);
        if (!jogadorRepository.existsById(id2)) throw new EntityNotFoundException("Jogador não encontrado: " + id2);

        // ---- Adversários em comum ----
        Map<String, Agg> opp1 = oponentes(id1, id2);
        Map<String, Agg> opp2 = oponentes(id2, id1);

        List<AdversarioComumDTO> comuns = opp1.keySet().stream()
                .filter(opp2::containsKey)
                .map(advId -> {
                    Agg a = opp1.get(advId);
                    Agg b = opp2.get(advId);
                    return new AdversarioComumDTO(advId, a.nome(), a.imagem(),
                            paraResultado(a), paraResultado(b), a.jogos() + b.jogos());
                })
                .sorted(Comparator.comparingInt(AdversarioComumDTO::jogosTotais).reversed()
                        .thenComparing(AdversarioComumDTO::nome, Comparator.nullsLast(String::compareToIgnoreCase)))
                .toList();

        // ---- Mata-mata ----
        DesempenhoMataMataDTO mm1 = desempenhoMataMata(id1);
        DesempenhoMataMataDTO mm2 = desempenhoMataMata(id2);

        // ---- Clubes ----
        List<ClubeDesempenhoDTO> clubes1 = insightsService.desempenhoPorClube(id1);
        List<ClubeDesempenhoDTO> clubes2 = insightsService.desempenhoPorClube(id2);
        ClubesComparacaoDTO clubes = new ClubesComparacaoDTO(
                insightsService.resumirClubes(clubes1),
                insightsService.resumirClubes(clubes2),
                clubesEmComum(clubes1, clubes2));

        // ---- Horário em comum ----
        DisponibilidadeComumDTO disponibilidade = disponibilidadeComum(id1, id2);

        return new ComparacaoExtrasDTO(
                comuns.size(),
                comuns.stream().limit(LIMITE_ADVERSARIOS_COMUNS).toList(),
                mm1, mm2, clubes, disponibilidade);
    }

    // ================= Adversários =================

    private Map<String, Agg> oponentes(String jogadorId, String ignorarId) {
        Map<String, Agg> mapa = new HashMap<>();
        juntar(mapa, partidaRepository.buscarOponentesComoMandante(jogadorId), jogadorId, ignorarId);
        juntar(mapa, partidaRepository.buscarOponentesComoVisitante(jogadorId), jogadorId, ignorarId);
        return mapa;
    }

    private void juntar(Map<String, Agg> mapa, List<OponenteProjecaoDTO> linhas, String selfId, String ignorarId) {
        for (OponenteProjecaoDTO o : linhas) {
            if (o.adversarioId() == null || o.adversarioId().equals(selfId) || o.adversarioId().equals(ignorarId)) continue;
            Agg agg = new Agg(o.nome(), o.imagem(), n(o.jogos()), n(o.vitorias()), n(o.empates()),
                    n(o.derrotas()), n(o.golsPro()), n(o.golsContra()));
            mapa.merge(o.adversarioId(), agg, Agg::somar);
        }
    }

    private ResultadoContraDTO paraResultado(Agg a) {
        return new ResultadoContraDTO(a.jogos(), a.v(), a.e(), a.d(), a.gp(), a.gc(), aproveitamento(a.v(), a.e(), a.jogos()));
    }

    // ================= Mata-mata =================

    private DesempenhoMataMataDTO desempenhoMataMata(String jogadorId) {
        List<FaseDesempenhoProjecaoDTO> linhas = partidaRepository.buscarDesempenhoPorTipoFase(jogadorId);

        int[] mm = new int[6];     // jogos, v, e, d, gp, gc
        int[] outros = new int[6];
        int penaltis = 0, vitoriasPenaltis = 0;

        for (FaseDesempenhoProjecaoDTO l : linhas) {
            boolean ehMataMata = "MATA_MATA".equals(String.valueOf(l.tipoTorneio()));
            int[] alvo = ehMataMata ? mm : outros;
            alvo[0] += n(l.jogos());
            alvo[1] += n(l.vitorias());
            alvo[2] += n(l.empates());
            alvo[3] += n(l.derrotas());
            alvo[4] += n(l.golsPro());
            alvo[5] += n(l.golsContra());
            if (ehMataMata) {
                penaltis += n(l.decididasPenaltis());
                vitoriasPenaltis += n(l.vitoriasPenaltis());
            }
        }

        return new DesempenhoMataMataDTO(mm[0] > 0, paraFase(mm), paraFase(outros), penaltis, vitoriasPenaltis);
    }

    private DesempenhoFaseDTO paraFase(int[] a) {
        return new DesempenhoFaseDTO(a[0], a[1], a[2], a[3], a[4], a[5], aproveitamento(a[1], a[2], a[0]));
    }

    // ================= Clubes =================

    private List<ClubeEmComumDTO> clubesEmComum(List<ClubeDesempenhoDTO> c1, List<ClubeDesempenhoDTO> c2) {
        Map<String, ClubeDesempenhoDTO> porId2 = c2.stream()
                .filter(c -> c.clubeId() != null)
                .collect(Collectors.toMap(ClubeDesempenhoDTO::clubeId, c -> c, (a, b) -> a));

        return c1.stream()
                .filter(c -> c.clubeId() != null && porId2.containsKey(c.clubeId()))
                .map(c -> new ClubeEmComumDTO(c.clubeId(), c.nome(), c.imagem(), c, porId2.get(c.clubeId())))
                .sorted(Comparator.comparingInt((ClubeEmComumDTO x) -> x.jogador1().jogos() + x.jogador2().jogos()).reversed())
                .limit(5)
                .toList();
    }

    // ================= Disponibilidade =================

    private DisponibilidadeComumDTO disponibilidadeComum(String id1, String id2) {
        Map<String, Integer> mascaras = disponibilidadeRepository
                .buscarAtuaisPorJogadores(List.of(id1, id2)).stream()
                .collect(Collectors.toMap(DisponibilidadeAtualProjecaoDTO::jogadorId,
                        DisponibilidadeAtualProjecaoDTO::mascara));

        Map<Integer, List<int[]>> dias1 = intervalosPorDia(mascaras.get(id1));
        Map<Integer, List<int[]>> dias2 = intervalosPorDia(mascaras.get(id2));

        boolean informou1 = !dias1.isEmpty();
        boolean informou2 = !dias2.isEmpty();

        if (!informou1 || !informou2) {
            return new DisponibilidadeComumDTO(informou1, informou2, 0, List.of());
        }

        List<JanelaComumDTO> janelas = new ArrayList<>();
        int total = 0;

        for (int dia = 1; dia <= 7; dia++) {
            List<int[]> a = dias1.get(dia);
            List<int[]> b = dias2.get(dia);
            if (a == null || b == null) continue;

            for (int[] inter : intersectar(a, b)) {
                int minutos = inter[1] - inter[0];
                if (minutos < MINUTOS_MINIMOS_JANELA) continue;
                janelas.add(new JanelaComumDTO(dia, formatar(inter[0]), formatar(inter[1]), minutos));
                total += minutos;
            }
        }

        return new DisponibilidadeComumDTO(true, true, total, janelas);
    }

    private Map<Integer, List<int[]>> intervalosPorDia(Integer mascara) {
        Map<Integer, List<int[]>> mapa = new HashMap<>();
        if (mascara == null) return mapa;

        DisponibilidadeMascara.paraGrade(mascara).forEach((dia, turnos) -> {
            for (TurnoDisponibilidade turno : turnos) {
                mapa.computeIfAbsent(numeroDoDia(dia), k -> new ArrayList<>())
                        .add(new int[]{turno.getInicioMinutos(), turno.getFimMinutos()});
            }
        });
        mapa.replaceAll((dia, lista) -> mesclar(lista));
        return mapa;
    }

    private int numeroDoDia(DiaSemana dia) {
        return dia.ordinal() + 1;
    }

    private List<int[]> mesclar(List<int[]> lista) {
        lista.sort(Comparator.comparingInt(x -> x[0]));
        List<int[]> resultado = new ArrayList<>();
        for (int[] atual : lista) {
            if (!resultado.isEmpty() && atual[0] <= resultado.get(resultado.size() - 1)[1]) {
                int[] ultimo = resultado.get(resultado.size() - 1);
                ultimo[1] = Math.max(ultimo[1], atual[1]);
            } else {
                resultado.add(new int[]{atual[0], atual[1]});
            }
        }
        return resultado;
    }

    /** Interseção de duas listas de intervalos já ordenados e sem sobreposição. */
    private List<int[]> intersectar(List<int[]> a, List<int[]> b) {
        List<int[]> resultado = new ArrayList<>();
        int i = 0, j = 0;
        while (i < a.size() && j < b.size()) {
            int inicio = Math.max(a.get(i)[0], b.get(j)[0]);
            int fim = Math.min(a.get(i)[1], b.get(j)[1]);
            if (inicio < fim) resultado.add(new int[]{inicio, fim});
            if (a.get(i)[1] < b.get(j)[1]) i++; else j++;
        }
        return resultado;
    }

    private int minutos(LocalTime t) {
        return t.getHour() * 60 + t.getMinute();
    }

    private String formatar(int minutos) {
        if (minutos >= FIM_DO_DIA) return "24:00";
        return String.format("%02d:%02d", minutos / 60, minutos % 60);
    }

    // ================= Utilidades =================

    private double aproveitamento(int v, int e, int jogos) {
        return jogos > 0 ? Math.round(((3.0 * v + e) / (3.0 * jogos)) * 1000.0) / 10.0 : 0.0;
    }

    private int n(Long valor) {
        return valor == null ? 0 : valor.intValue();
    }
}