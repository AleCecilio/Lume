package br.com.uemg.prog3.voicelog;

/**
 * Ações disparadas pelos adapters (lista e páginas). Quem executa de verdade
 * (banco, arquivos, diálogos) é a DiarioActivity.
 */
public interface AudioActionListener {
    void onToggleFavorite(AudioModel audio);

    void onRename(AudioModel audio);

    void onShare(AudioModel audio);

    void onDelete(AudioModel audio);

    /** Chamado a cada alteração no bloco de notas da página. */
    void onNoteChanged(AudioModel audio, String note);

    /** Abrir este item (posição na lista) como página do diário. */
    void onOpenPage(int position);
}
