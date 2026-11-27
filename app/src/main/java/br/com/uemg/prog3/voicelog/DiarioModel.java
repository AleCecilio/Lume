package br.com.uemg.prog3.voicelog;

import android.graphics.Color;

/**
 * Sub-diário (caderno/seção). Cada sub-diário agrupa vários registros de voz.
 */
public class DiarioModel {

    /** Cores de etiqueta oferecidas ao criar/editar um caderno. */
    public static final String[] CORES = {
            "#81B64C", // verde
            "#4A90D9", // azul
            "#9B6DD6", // roxo
            "#E5A93B", // âmbar
            "#CA3431"  // vermelho
    };

    private long id;
    private String nome;
    private String descricao;
    private String corEtiqueta;
    private String dataCriacao;
    private int totalRegistros; // preenchido só na listagem (COUNT), não é coluna

    public DiarioModel(long id, String nome, String descricao, String corEtiqueta,
                       String dataCriacao, int totalRegistros) {
        this.id = id;
        this.nome = nome;
        this.descricao = descricao;
        this.corEtiqueta = corEtiqueta;
        this.dataCriacao = dataCriacao;
        this.totalRegistros = totalRegistros;
    }

    public long getId() { return id; }
    public String getNome() { return nome; }
    public void setNome(String nome) { this.nome = nome; }
    public String getDescricao() { return descricao; }
    public void setDescricao(String descricao) { this.descricao = descricao; }
    public String getCorEtiqueta() { return corEtiqueta; }
    public void setCorEtiqueta(String corEtiqueta) { this.corEtiqueta = corEtiqueta; }
    public String getDataCriacao() { return dataCriacao; }
    public int getTotalRegistros() { return totalRegistros; }

    /** Cor da etiqueta como int; se o texto estiver inválido, usa o verde padrão. */
    public int getCorInt() {
        try {
            return Color.parseColor(corEtiqueta);
        } catch (IllegalArgumentException | NullPointerException e) {
            return Color.parseColor(CORES[0]);
        }
    }
}
