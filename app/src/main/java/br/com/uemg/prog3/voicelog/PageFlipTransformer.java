package br.com.uemg.prog3.voicelog;

import android.view.View;

import androidx.annotation.NonNull;
import androidx.viewpager2.widget.ViewPager2;

/**
 * Efeito de "virar página" do ViewPager2:
 *  - a página atual gira em torno da lombada (borda esquerda) e sai de cena;
 *  - a próxima página fica parada por baixo e cresce levemente ao ser revelada.
 *
 * Se preferir a virada no sentido oposto, troque o sinal de "position * 90f".
 */
public class PageFlipTransformer implements ViewPager2.PageTransformer {

    @Override
    public void transformPage(@NonNull View page, float position) {
        int w = page.getWidth();
        int h = page.getHeight();

        // Fora da tela: esconde e zera tudo para o reaproveitamento da view
        if (position <= -1f || position >= 1f) {
            page.setAlpha(0f);
            page.setTranslationX(0f);
            page.setRotationY(0f);
            page.setScaleX(1f);
            page.setScaleY(1f);
            page.setTranslationZ(0f);
            return;
        }

        page.setCameraDistance(Math.max(w, 1) * 12f);

        if (position <= 0f) {
            // Página que está virando (fica acima da próxima)
            page.setPivotX(0f);
            page.setPivotY(h / 2f);
            page.setTranslationX(-position * w); // anula o deslize padrão: fica presa à lombada
            page.setRotationY(position * 90f);
            page.setScaleX(1f);
            page.setScaleY(1f);
            page.setTranslationZ(1f);
            page.setAlpha(position < -0.8f ? (1f + position) / 0.2f : 1f);
        } else {
            // Página que está sendo revelada (parada por baixo)
            float scale = 0.92f + 0.08f * (1f - position);
            page.setPivotX(w / 2f);
            page.setPivotY(h / 2f);
            page.setTranslationX(-position * w);
            page.setRotationY(0f);
            page.setScaleX(scale);
            page.setScaleY(scale);
            page.setTranslationZ(0f);
            page.setAlpha(1f);
        }
    }
}
