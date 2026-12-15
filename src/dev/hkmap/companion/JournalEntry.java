package dev.hkmap.companion;

/** One field-note row. Unknown data must never be counted as a loss or a confirmed absence. */
record JournalEntry(String name, String value, String detail, String group, State state) {
    enum State { YES, NO, SEEN, UNKNOWN, INFO }
}
