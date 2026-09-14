package zvezdo4et.cometbrowser.util;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.io.File;
import java.io.IOException;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;

public final class AtomicJsonWriter {

    private AtomicJsonWriter() {
    }

    public static void write(ObjectMapper mapper, File target, Object value) throws IOException {
        File parent = target.getParentFile();
        if (parent != null) parent.mkdirs();

        File tmp = new File(parent, target.getName() + ".tmp");
        mapper.writerWithDefaultPrettyPrinter().writeValue(tmp, value);

        if (target.exists() && target.length() > 0) {
            File bak = new File(parent, target.getName() + ".bak");
            Files.copy(target.toPath(), bak.toPath(), StandardCopyOption.REPLACE_EXISTING);
        }

        try {
            Files.move(tmp.toPath(), target.toPath(),
                    StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        } catch (AtomicMoveNotSupportedException e) {
            Files.move(tmp.toPath(), target.toPath(), StandardCopyOption.REPLACE_EXISTING);
        }
    }

    public static <T> T readWithFallback(ObjectMapper mapper, File target, TypeReference<T> type) throws IOException {
        try {
            return mapper.readValue(target, type);
        } catch (IOException primaryError) {
            File bak = new File(target.getParentFile(), target.getName() + ".bak");
            if (bak.exists()) {
                T result = mapper.readValue(bak, type);
                Files.copy(bak.toPath(), target.toPath(), StandardCopyOption.REPLACE_EXISTING);
                return result;
            }
            throw primaryError;
        }
    }
}