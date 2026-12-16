package course.repository.db;

import course.domain.Movie;
import course.domain.Screening;
import course.lib.PageRequest;
import course.repository.RepositoryException;
import course.repository.ScreeningRepository;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;

/**
 * Screenings stored in table screenings; each screening is read together with
 * its movie (JOIN movies), so the reports can use the movie directly.
 */
public class ScreeningDbRepository implements ScreeningRepository {
    private static final int PAGE_SIZE = 50;

    private final String url;
    private final String username;
    private final String password;

    // partea comuna a tuturor interogarilor: proiectia si filmul ei
    private static final String SELECT = """
            SELECT s.id, s.date_time, s.hall, s.price, s.capacity, s.free_seats,
                   m.id AS movie_id, m.title, m.director, m.year, m.duration_minutes
            FROM screenings s JOIN movies m ON m.id = s.movie_id
            """;

    /**
     *
     * @param url      - the JDBC url of the database
     * @param username - the database user
     * @param password - the password of the database user
     */
    public ScreeningDbRepository(String url, String username, String password) {
        this.url = url;
        this.username = username;
        this.password = password;
    }

    /**
     * @param rs - a row of the SELECT above
     * @return the screening (with its movie) from the current row
     * @throws SQLException if a column cannot be read
     */
    private Screening extract(ResultSet rs) throws SQLException {
        Movie movie = new Movie(rs.getString("title"), rs.getString("director"),
                rs.getInt("year"), rs.getInt("duration_minutes"));
        movie.setId(rs.getLong("movie_id"));
        Screening s = new Screening(movie, rs.getTimestamp("date_time").toLocalDateTime(),
                rs.getString("hall"), rs.getDouble("price"), rs.getInt("capacity"));
        s.setFreeSeats(rs.getInt("free_seats"));
        s.setId(rs.getLong("id"));
        return s;
    }

    /**
     * @param sql    - the query, with "?" placeholders
     * @param params - the values for the placeholders, in order
     * @return the screenings returned by the query
     * @throws RepositoryException if a database access error occurs
     */
    private List<Screening> query(String sql, Object... params) {
        List<Screening> screenings = new ArrayList<>();
        try (Connection connection = DriverManager.getConnection(url, username, password);
             PreparedStatement ps = connection.prepareStatement(sql)) {
            for (int i = 0; i < params.length; i++)
                ps.setObject(i + 1, params[i]);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next())
                    screenings.add(extract(rs));
            }
        } catch (SQLException e) {
            throw new RepositoryException("Eroare la citirea proiectiilor: " + e.getMessage(), e);
        }
        return screenings;
    }

    @Override
    public Optional<Screening> findOne(Long id) {
        if (id == null)
            throw new IllegalArgumentException("id must be not null");
        return query(SELECT + " WHERE s.id = ?", id).stream().findFirst();
    }

    @Override
    public Iterable<Screening> findAll() {
        return query(SELECT + " ORDER BY s.date_time");
    }

    /**
     * Reads the screenings page by page, only when the stream asks for them:
     * at most one page is in memory, never the whole table.
     *
     * @return a sequential stream over all the screenings, ordered by id
     * @throws RepositoryException if a database access error occurs
     */
    @Override
    public Stream<Screening> streamOk() {
        // pagina goala = nu mai sunt proiectii; takeWhile opreste iterarea infinita a paginilor
        return Stream.iterate(new PageRequest(1, PAGE_SIZE), PageRequest::next)
                .map(this::findPage)
                .takeWhile(page -> !page.isEmpty())
                .flatMap(List::stream);
    }

    /**
     * @param pr - the page to be returned
     * @return the screenings on the page, ordered by id (an empty list - after the last page)
     * @throws RepositoryException if a database access error occurs
     */
    private List<Screening> findPage(PageRequest pr) {
        // ORDER BY id: fiecare rand are o singura pozitie, deci paginile nu se suprapun
        return query(SELECT + " ORDER BY s.id LIMIT ? OFFSET ?", pr.pageSize(), pr.offset());
    }

    @Override
    public List<Screening> findBetween(LocalDateTime from, LocalDateTime to) {
        if (from == null || to == null)
            throw new IllegalArgumentException("from and to must be not null");
        return query(SELECT + " WHERE date_time BETWEEN ? AND ? ORDER BY date_time", Timestamp.valueOf(from), Timestamp.valueOf(to));
    }

    @Override
    public List<Screening> findFrom(LocalDateTime from) {
        if (from == null)
            throw new IllegalArgumentException("from must be not null");
        return query(SELECT + " WHERE s.date_time >= ? ORDER BY s.date_time", Timestamp.valueOf(from));
    }

    @Override
    public Optional<Screening> save(Screening entity) {
        if (entity == null)
            throw new IllegalArgumentException("entity must be not null");
        String sql = "INSERT INTO screenings (movie_id, date_time, hall, price, capacity, free_seats) VALUES (?, ?, ?, ?, ?, ?)";
        try (Connection connection = DriverManager.getConnection(url, username, password);
             PreparedStatement ps = connection.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setLong(1, entity.getMovie().getId());
            ps.setTimestamp(2, Timestamp.valueOf(entity.getDateTime()));
            ps.setString(3, entity.getHall());
            ps.setDouble(4, entity.getPrice());
            ps.setInt(5, entity.getCapacity());
            ps.setInt(6, entity.getFreeSeats());
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                keys.next();
                entity.setId(keys.getLong("id"));
            }
        } catch (SQLException e) {
            throw new RepositoryException("Eroare la save: " + e.getMessage(), e);
        }
        return Optional.empty();
    }

    @Override
    public Optional<Screening> delete(Long id) {
        Optional<Screening> found = findOne(id);
        if (found.isEmpty())
            return found;
        try (Connection connection = DriverManager.getConnection(url, username, password);
             PreparedStatement ps = connection.prepareStatement("DELETE FROM screenings WHERE id = ?")) {
            ps.setLong(1, id);
            ps.executeUpdate();
        } catch (SQLException e) {
            throw new RepositoryException("Eroare la delete: " + e.getMessage(), e);
        }
        return found;
    }

    /**
     * Only the free seats change after a sale, so only free_seats is updated.
     *
     * @param entity - the screening with the new number of free seats, must not be null
     * @return Optional.empty() - if the screening is updated,
     * otherwise an Optional with the entity (e.g. the id does not exist)
     * @throws IllegalArgumentException if the given entity or its id is null
     * @throws RepositoryException      if a database access error occurs
     */
    @Override
    public Optional<Screening> update(Screening entity) {
        if (entity == null)
            throw new IllegalArgumentException("entity must be not null");
        if (entity.getId() == null)
            throw new IllegalArgumentException("id must be not null");
        try (Connection connection = DriverManager.getConnection(url, username, password);
             PreparedStatement ps = connection.prepareStatement(
                     "UPDATE screenings SET free_seats = ? WHERE id = ?")) {
            ps.setInt(1, entity.getFreeSeats());
            ps.setLong(2, entity.getId());
            int rows = ps.executeUpdate();
            return rows == 0 ? Optional.of(entity) : Optional.empty();
        } catch (SQLException e) {
            throw new RepositoryException("Eroare la update: " + e.getMessage(), e);
        }
    }


    @Override
    public boolean sellTickets(Long screeningId, int tickets) {
        try (Connection connection = DriverManager.getConnection(url, username, password);
             PreparedStatement ps = connection.prepareStatement(
                     "UPDATE screenings SET free_seats = free_seats - ? WHERE id = ? AND free_seats >= ?")) {
            ps.setInt(1, tickets);
            ps.setLong(2, screeningId);
            ps.setInt(3, tickets);
            int rows = ps.executeUpdate();
            return rows != 0;
        } catch (SQLException e) {
            throw new RepositoryException("Eroare la update: " + e.getMessage(), e);
        }
    }
}
