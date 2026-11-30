package id.openkasir.repo;

import id.openkasir.model.Identifiable;
import java.io.*;
import java.nio.file.*;
import java.util.*;

/** Repository berbasis file (serialisasi Java). Data disimpan di memori dan ditulis ulang di background. */
public class FileRepository<T extends Identifiable & Serializable> implements Repository<T> {
    private final Path file;
    private final Map<String, T> data = new LinkedHashMap<>();

    public FileRepository(Path dir, String name) {
        this.file = dir.resolve(name + ".dat");
        load();
    }

    @SuppressWarnings("unchecked")
    private void load() {
        if (!Files.exists(file)) return;
        try (ObjectInputStream in = new ObjectInputStream(new BufferedInputStream(Files.newInputStream(file)))) {
            List<T> items = (List<T>) in.readObject();
            for (T item : items) data.put(item.getId(), item);
        } catch (IOException | ClassNotFoundException | ClassCastException e) {
            try {
                Files.move(file, file.resolveSibling(file.getFileName() + ".corrupt"),
                        StandardCopyOption.REPLACE_EXISTING);
            } catch (IOException ignored) {
                // abaikan: data baru akan menimpa file lama
            }
        }
    }

    @Override
    public synchronized List<T> findAll() {
        return new ArrayList<>(data.values());
    }

    @Override
    public synchronized Optional<T> findById(String id) {
        return Optional.ofNullable(data.get(id));
    }

    @Override
    public synchronized void save(T item) {
        data.put(item.getId(), item);
        persist();
    }

    @Override
    public synchronized void delete(String id) {
        if (data.remove(id) != null) persist();
    }

    /** Serialisasi dilakukan di thread pemanggil (konsisten), penulisan file di background. */
    private void persist() {
        byte[] bytes;
        try (ByteArrayOutputStream bos = new ByteArrayOutputStream();
             ObjectOutputStream out = new ObjectOutputStream(bos)) {
            out.writeObject(new ArrayList<>(data.values()));
            out.flush();
            bytes = bos.toByteArray();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        Persistence.submit(() -> write(bytes));
    }

    private void write(byte[] bytes) {
        try {
            Path tmp = file.resolveSibling(file.getFileName() + ".tmp");
            Files.write(tmp, bytes);
            try {
                Files.move(tmp, file, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
            } catch (AtomicMoveNotSupportedException e) {
                Files.move(tmp, file, StandardCopyOption.REPLACE_EXISTING);
            }
        } catch (IOException e) {
            System.err.println("Gagal menyimpan " + file + ": " + e.getMessage());
        }
    }
}
