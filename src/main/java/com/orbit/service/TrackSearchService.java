package com.orbit.service;

import com.orbit.exception.ApiException;
import com.orbit.model.Track;
import javafx.beans.property.SimpleStringProperty;
import javafx.beans.property.StringProperty;
import javafx.concurrent.Service;
import javafx.concurrent.Task;

import java.util.List;

/**
 * A reusable background "search" job.
 *
 * <p><b>Java concept:</b> {@link Service} is a restartable {@link Task} factory. Each call to
 * {@code restart()} cancels the running search (if any) and starts a new one, which is
 * exactly what we want when the user types a new query before the old answer arrived.
 * Its state ({@code onSucceeded}, {@code onFailed}) is handled on the JavaFX thread.
 *
 * <p>The query is a JavaFX <i>property</i> (an observable value).
 */
public class TrackSearchService extends Service<List<Track>> {

    private final MusicSource source;
    private final StringProperty query = new SimpleStringProperty("");

    public TrackSearchService(MusicSource source) {
        this.source = source;
    }

    public StringProperty queryProperty() {
        return query;
    }

    @Override
    protected Task<List<Track>> createTask() {
        final String wanted = query.get(); // read now, on the JavaFX thread
        return new Task<>() {
            @Override
            protected List<Track> call() throws ApiException {
                return source.search(wanted); // runs on a worker thread
            }
        };
    }
}
