package com.snowikss.fadedworld.client.scheme;

/** Where a scheme is drawn: the game or a picture made without it (tools/preview/scheme.sh). Colours are ARGB, one for each corner. */
public interface SchemePen {
    void tri(float x0, float y0, int c0, float x1, float y1, int c1, float x2, float y2, int c2);
}
