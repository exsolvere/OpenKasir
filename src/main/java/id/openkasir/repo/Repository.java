package id.openkasir.repo;

import id.openkasir.model.Identifiable;
import java.util.List;
import java.util.Optional;

/** Kontrak penyimpanan generik. Implementasi bisa diganti (file, SQLite, dll). */
public interface Repository<T extends Identifiable> {
    List<T> findAll();

    Optional<T> findById(String id);

    void save(T item);

    void delete(String id);
}
