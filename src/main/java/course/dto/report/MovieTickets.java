package course.dto.report;

import course.domain.Movie;

/**
 * R2: a movie and the number of tickets sold for all its screenings.
 */
public record MovieTickets(Movie movie, int tickets) {
}
