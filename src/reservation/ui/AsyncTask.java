package reservation.ui;

import javax.swing.SwingWorker;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutionException;
import java.util.function.Consumer;

/**
 * Exécute les opérations réseau / JDBC hors du thread Swing (SwingWorker) pour ne jamais bloquer l'interface.
 * Les callbacks onSuccess / onError sont exécutés sur le thread Swing (EDT).
 */
public final class AsyncTask {
    private AsyncTask() { }

    public static <T> void run(Callable<T> travail, Consumer<T> onSuccess, Consumer<Throwable> onError) {
        new SwingWorker<T, Void>() {
            @Override protected T doInBackground() throws Exception {
                return travail.call();
            }

            @Override protected void done() {
                try {
                    T resultat = get();
                    if (onSuccess != null) onSuccess.accept(resultat);
                } catch (ExecutionException e) {
                    if (onError != null) onError.accept(e.getCause() != null ? e.getCause() : e);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                }
            }
        }.execute();
    }
}
