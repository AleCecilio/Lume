package br.com.uemg.prog3.voicelog;

// Acoes disparadas pelos adapters; quem executa e a DiarioActivity
public interface AudioActionListener {
    void onToggleFavorite(AudioModel audio);

    void onRename(AudioModel audio);

    void onShare(AudioModel audio);

    void onDelete(AudioModel audio);

    void onNoteChanged(AudioModel audio, String note);

    // Abre o item da lista como pagina do caderno
    void onOpenPage(int position);

    // Setas laterais da pagina (-1 anterior, +1 proxima)
    void onNavigate(int delta);
}
