package dev.hkmap.companion;

import android.net.LocalSocket;
import android.net.LocalSocketAddress;
import android.os.Process;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.HashSet;
import java.util.Set;

/** Invoked on a background thread only while the journal is open. */
final class JournalReader {
    private static final Set<String> FIELDS = fields();

    private static Set<String> fields() {
        Set<String> keys = new HashSet<>(KnightJournal.fields());
        keys.addAll(BossJournal.fields());
        keys.addAll(AreaJournal.fields());
        keys.addAll(NpcJournal.fields());
        return Set.copyOf(keys);
    }

    static JournalSnapshot load(int slot) throws IOException {
        try (LocalSocket socket = new LocalSocket()) {
            socket.connect(new LocalSocketAddress("hk-map-journal-" + Process.myUid()));
            socket.setSoTimeout(2500);
            if (socket.getPeerCredentials().getUid() != 2000) throw new IOException("Wrong reader");
            String request = slot + " " + String.join(" ", FIELDS) + "\n";
            socket.getOutputStream().write(request.getBytes(StandardCharsets.US_ASCII));
            return JournalSnapshot.read(slot, FIELDS, socket.getInputStream());
        }
    }
}
