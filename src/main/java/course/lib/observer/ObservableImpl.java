package course.lib.observer;

import course.lib.event.Event;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * The observer list written once; a service extends this class
 * and only calls notifyObservers(...) after each change.
 *
 * @param <E> - type of the events
 */
public class ObservableImpl<E extends Event> implements Observable<E> {
    // notifyObservers ruleaza pe un thread al executorului, iar o fereastra poate fi inchisa
    // (removeObserver) pe thread-ul JavaFX in acelasi timp -> lista trebuie sa fie thread-safe
    private final List<Observer<E>> observers = new CopyOnWriteArrayList<>();

    @Override
    public void addObserver(Observer<E> observer) {
        observers.add(observer);
    }

    @Override
    public void removeObserver(Observer<E> observer) {
        observers.remove(observer);
    }

    @Override
    public void notifyObservers(E event) {
        observers.forEach(o -> o.update(event));
    }
}
