package com.rommat.medusaos;

import android.content.Context;
import android.graphics.Rect;
import android.view.View;
import android.widget.HorizontalScrollView;

/** Riga di card a scorrimento orizzontale: la card a fuoco viene portata al centro con scroll morbido. */
public class CardRow extends HorizontalScrollView {

    public CardRow(Context c) {
        super(c);
        setHorizontalScrollBarEnabled(false);
        setOverScrollMode(OVER_SCROLL_NEVER);
        setFocusable(false);
        setClipChildren(false);
        setClipToPadding(false);
    }

    /** Disattiva lo scroll automatico "minimo": lo gestiamo noi in centerOn(). */
    @Override
    protected int computeScrollDeltaToGetChildRectOnScreen(Rect rect) {
        return 0;
    }

    public void centerOn(View card) {
        int target = card.getLeft() + card.getWidth() / 2 - getWidth() / 2;
        smoothScrollTo(Math.max(0, target), 0);
    }
}
