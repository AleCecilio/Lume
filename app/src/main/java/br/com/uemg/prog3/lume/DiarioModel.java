package br.com.uemg.prog3.voicelog;

import android.graphics.Color;

public class DiarioModel {

    // Id reservado para o diario virtual de favoritos (nao existe na tabela)
    public static final long ID_FAVORITOS = -1L;

    public static final String[] CORES = {
            "#81B64C", // verde
            "#4A90D9", // azul
            "#9B6DD6", // roxo
            "#E5A93B", // ambar
            "#CA3431"  // vermelho
    };

    private final long id;
    private String nome;
    private String descricao;
    private String corEtiqueta;
    private final String dataCriacao;
    private final int totalRegistros; // vem do COUNT da listagem

    public DiarioModel(long id, String nome, String descricao, String corEtiqueta,
                       String dataCriacao, int totalRegistros) {
        this.id = id;
        this.nome = nome;
        this.descricao = descricao;
        this.corEtiqueta = corEtiqueta;
        this.dataCriacao = dataCriacao;
        this.totalRegistros = totalRegistros;
    }

    public static DiarioModel favoritos(int total, String nome, String descricao) {
        return new DiarioModel(ID_FAVORITOS, nome, descricao, "#D4AF37", null, total);
    }

    public boolean isFavoritos() { return id == ID_FAVORITOS; }
    public long getId() { return id; }
    public String getNome() { return nome; }
    public void setNome(String nome) { this.nome = nome; }
    public String getDescricao() { return descricao; }
    public void setDescricao(String descricao) { this.descricao = descricao; }
    public String getCorEtiqueta() { return corEtiqueta; }
    public void setCorEtiqueta(String corEtiqueta) { this.corEtiqueta = corEtiqueta; }
    public String getDataCriacao() { return dataCriacao; }
    public int getTotalRegistros() { return totalRegistros; }

    public int getCorInt() {
        try {
            return Color.parseColor(corEtiqueta);
        } catch (IllegalArgumentException | NullPointerException e) {
            return Color.parseColor(CORES[0]);
        }
    }
}
