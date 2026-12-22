package com.snowikss.fadedmarks;

/** A stretch of the recording, both ends in seconds, the end not included. */
public record Span(int from, int to, Kind kind) {
    public enum Kind {
        BUILD("Стройка", Advice.TIMELAPSE),
        PAUSE("Пауза", Advice.TRIM),
        AFK("АФК", Advice.TRIM),
        AWAY("Не в мире: меню или загрузка", Advice.TRIM),
        DIG("Молча копает", Advice.TRIM),
        SCREEN("Молча возится в инвентаре или меню", Advice.TRIM),
        WALK("Молча идёт", Advice.TRIM),
        LISTEN("Замер, рядом опасность или жуткий звук", Advice.KEEP),
        STILL("Стоит и молчит, но смотрит по сторонам", Advice.KEEP);

        public final String text;
        public final Advice advice;

        Kind(String text, Advice advice) {
            this.text = text;
            this.advice = advice;
        }
    }

    public enum Advice { TRIM, TIMELAPSE, KEEP }

    public int length() {
        return to - from;
    }
}
