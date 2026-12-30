package com.rks.application.times;

import com.rks.application.erro.ErroDeRegra;
import com.rks.application.imagens.ImageStorage;
import com.rks.infra.persistencia.ParticipacaoRepositorio;
import com.rks.infra.persistencia.TimeRepositorio;
import com.rks.infra.persistencia.entidade.TimeEntidade;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Pattern;

/** Gestão de Times (FR-4): tag única sem diferenciar maiúsculas; excluir é bloqueado com Partidas finalizadas. */
@Service
public class TimeService {

    public record Time(UUID id, String nome, String tag, String logoUrl, String corCampo, String corFigura, String figura,
                       Instant criadoEm) {
    }

    /** Personalização do brasão; campo nulo volta ao desenho derivado do id. */
    public record Brasao(String corCampo, String corFigura, String figura) {
        public static final Brasao PADRAO = new Brasao(null, null, null);
    }

    private static final Pattern COR = Pattern.compile("#[0-9a-f]{6}");
    private static final Set<String> FIGURAS = Set.of("BANDA", "ASNA", "ONDAS", "QUARTOS", "ASPA", "PALAS", "CRUZ", "LISA");

    private final TimeRepositorio times;
    private final ParticipacaoRepositorio participacoes;
    private final ImageStorage armazenamento;

    public TimeService(TimeRepositorio times, ParticipacaoRepositorio participacoes, ImageStorage armazenamento) {
        this.times = times;
        this.participacoes = participacoes;
        this.armazenamento = armazenamento;
    }

    @Transactional(readOnly = true)
    public List<Time> listar() {
        return times.findAllByOrderByNomeAsc().stream().map(this::paraDto).toList();
    }

    @Transactional(readOnly = true)
    public Time buscar(UUID id) {
        return paraDto(obter(id));
    }

    @Transactional
    public Time criar(String nome, String tag, Brasao brasao) {
        TimeEntidade t = new TimeEntidade();
        preencher(t, nome, tag);
        aplicar(t, brasao);
        return paraDto(times.save(t));
    }

    @Transactional
    public Time atualizar(UUID id, String nome, String tag, Brasao brasao) {
        TimeEntidade t = obter(id);
        preencher(t, nome, tag);
        aplicar(t, brasao);
        return paraDto(times.save(t));
    }

    @Transactional
    public void excluir(UUID id) {
        TimeEntidade t = obter(id);
        long finalizadas = times.contarPartidasFinalizadas(id);
        if (finalizadas > 0) {
            throw ErroDeRegra.conflito("TIME_COM_PARTIDAS_FINALIZADAS",
                    "O Time tem " + finalizadas + " Partidas finalizadas e não pode ser excluído.",
                    Map.of("partidasFinalizadas", finalizadas));
        }
        if (!participacoes.findByTimeId(id).isEmpty()) {
            throw ErroDeRegra.conflito("TIME_EM_CAMPEONATO", "Remova o Time dos Campeonatos antes de excluí-lo.");
        }
        times.delete(t);
    }

    private TimeEntidade obter(UUID id) {
        return times.findById(id).orElseThrow(() -> ErroDeRegra.naoEncontrado("TIME_NAO_ENCONTRADO", "Time não encontrado."));
    }

    private void preencher(TimeEntidade t, String nome, String tag) {
        String nomeLimpo = nome == null ? "" : nome.strip();
        String tagLimpa = tag == null ? "" : tag.strip();
        if (nomeLimpo.isEmpty() || nomeLimpo.length() > 120) {
            throw ErroDeRegra.regra("NOME_INVALIDO", "O nome do Time é obrigatório e vai até 120 caracteres.");
        }
        if (tagLimpa.isEmpty() || tagLimpa.length() > 10) {
            throw ErroDeRegra.regra("TAG_INVALIDA", "A tag do Time é obrigatória e vai até 10 caracteres.");
        }
        String chave = tagLimpa.toLowerCase(Locale.ROOT);
        times.findByTagKey(chave).filter(outro -> !outro.getId().equals(t.getId())).ifPresent(outro -> {
            throw ErroDeRegra.conflito("TAG_JA_CADASTRADA", "Já existe um Time com a tag " + tagLimpa + ".",
                    Map.of("timeId", outro.getId()));
        });
        t.setNome(nomeLimpo);
        t.setTag(tagLimpa);
        t.setTagKey(chave);
    }

    private void aplicar(TimeEntidade t, Brasao brasao) {
        t.setCorCampo(cor(brasao.corCampo()));
        t.setCorFigura(cor(brasao.corFigura()));
        String figura = vazioParaNulo(brasao.figura());
        if (figura != null && !FIGURAS.contains(figura)) {
            throw ErroDeRegra.regra("FIGURA_INVALIDA", "Escolha uma das figuras do brasão.");
        }
        t.setFigura(figura);
    }

    private static String cor(String valor) {
        String limpa = vazioParaNulo(valor);
        if (limpa == null) {
            return null;
        }
        limpa = limpa.toLowerCase(Locale.ROOT);
        if (!COR.matcher(limpa).matches()) {
            throw ErroDeRegra.regra("COR_INVALIDA", "Use uma cor no formato #rrggbb.");
        }
        return limpa;
    }

    private static String vazioParaNulo(String valor) {
        return valor == null || valor.isBlank() ? null : valor.strip();
    }

    /** O banco guarda só a chave do objeto; a tela recebe a URL pública (ou nada, e mostra o avatar de iniciais). */
    Time paraDto(TimeEntidade t) {
        return new Time(t.getId(), t.getNome(), t.getTag(), armazenamento.publicUrl(t.getLogoUrl()),
                t.getCorCampo(), t.getCorFigura(), t.getFigura(), t.getCriadoEm());
    }
}
