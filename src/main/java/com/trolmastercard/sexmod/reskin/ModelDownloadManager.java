package com.trolmastercard.sexmod.reskin;

import com.trolmastercard.sexmod.Main;
import java.io.BufferedInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * A selective, resumable downloader for {@link ArchiveIndex} packs. One daemon worker downloads one pack at a time into the
 * custom-models folder, writing {@code <name>.part} until the file is complete, so closing the screen, pausing or a crash leaves
 * a resumable partial file instead of losing the transfer.
 * <p>
 * {@link #pause()} is cooperative: the worker finishes its current 64 KB chunk, closes the stream and waits. {@link #resume()}
 * reopens the request with {@code Range: bytes=<part length>-}; a server that ignores the range answers 200 and the file starts
 * over. Single thread, single connection, no pack contents in memory, a disk space check before every file, and the screen only
 * reads an immutable {@link Snapshot}. Nothing here touches Minecraft.
 */
public final class ModelDownloadManager {
    public static final ModelDownloadManager INSTANCE = new ModelDownloadManager();
    private static final int BUFFER = 65536;
    private static final long RESERVE_BYTES = 64L * 1024L * 1024L;
    /** A single pack may not claim to be bigger than this. */
    private static final long MAX_PACK = 4L * 1024L * 1024L * 1024L;

    public enum Status { IDLE, RUNNING, DOWNLOADING, PAUSED, DONE, FAILED, CANCELLED }

    private static final class Task {
        final ArchiveIndex.Pack pack;
        final Path dest;
        volatile Status status = Status.IDLE;

        Task(ArchiveIndex.Pack pack, Path dest) {
            this.pack = pack;
            this.dest = dest;
        }
    }

    /** What the screen shows. */
    public record Snapshot(Status status, int total, int finished, int failed, long doneBytes, long totalBytes, long currentDone, long currentTotal, long speedBps, String current, String error) {}

    private static final class PauseSignal extends IOException {}

    private static final class CancelSignal extends IOException {}

    private final Object lock = new Object();
    private final List<Task> tasks = new ArrayList<>();
    private volatile Status status = Status.IDLE;
    private volatile boolean pauseRequested;
    private volatile boolean cancelRequested;
    private volatile long baseDone;
    private volatile long doneBytes;
    private volatile long totalBytes;
    private volatile long currentDone;
    private volatile long currentTotal;
    private volatile long speedBps;
    private volatile String current = "";
    private volatile String error = "";
    private Runnable onDone;

    private ModelDownloadManager() {}

    public boolean isBusy() {
        Status now = this.status;
        return now == Status.RUNNING || now == Status.PAUSED;
    }

    /** Starts a batch; false when one is already running or a destination is unsafe. */
    public boolean start(List<ArchiveIndex.Pack> packs, Path root, Runnable onDone) {
        if (packs == null || packs.isEmpty() || this.isBusy()) return false;
        List<Task> copy = new ArrayList<>();
        try {
            for (ArchiveIndex.Pack pack : packs) copy.add(new Task(pack, destFor(root, pack.path)));
        } catch (IOException exception) {
            this.error = "Invalid destination: " + exception.getMessage();
            this.status = Status.FAILED;
            return false;
        }
        synchronized (this) {
            if (this.isBusy()) return false;
            this.tasks.clear();
            this.tasks.addAll(copy);
            this.onDone = onDone;
            this.error = "";
            this.current = "";
            this.currentDone = 0L;
            this.currentTotal = 0L;
            this.doneBytes = 0L;
            this.speedBps = 0L;
            long total = 0L;
            for (Task task : copy) total += Math.max(0L, task.pack.size);
            this.totalBytes = total;
            this.baseDone = 0L;
            this.pauseRequested = false;
            this.cancelRequested = false;
            this.status = Status.RUNNING;
        }
        Thread worker = new Thread(this::runBatch, "sexmod-model-download");
        worker.setDaemon(true);
        worker.start();
        return true;
    }

    public void pause() {
        if (this.status == Status.RUNNING) this.pauseRequested = true;
    }

    public void resume() {
        synchronized (this.lock) {
            this.pauseRequested = false;
            this.lock.notifyAll();
        }
    }

    public void cancel() {
        synchronized (this.lock) {
            this.cancelRequested = true;
            this.pauseRequested = false;
            this.lock.notifyAll();
        }
    }

    public Snapshot snapshot() {
        int finished = 0;
        int failed = 0;
        synchronized (this) {
            for (Task task : this.tasks) {
                if (task.status == Status.DONE) finished++;
                else if (task.status == Status.FAILED) failed++;
            }
            return new Snapshot(this.status, this.tasks.size(), finished, failed, this.doneBytes, this.totalBytes, this.currentDone, this.currentTotal, this.speedBps, this.current, this.error);
        }
    }

    private void runBatch() {
        int finished = 0;
        int failed = 0;
        try {
            for (Task task : new ArrayList<>(this.tasks)) {
                if (this.cancelRequested) break;
                this.waitWhilePaused();
                if (this.cancelRequested) break;
                this.current = task.pack.name;
                this.currentDone = partLength(partOf(task.dest));
                this.currentTotal = Math.max(0L, task.pack.size);
                this.baseDone = this.doneBytes;
                task.status = Status.DOWNLOADING;
                boolean done = false;
                while (!done) {
                    try {
                        this.download(task);
                        task.status = Status.DONE;
                        finished++;
                        this.doneBytes = this.baseDone + Math.max(task.pack.size, this.currentDone);
                        done = true;
                    } catch (PauseSignal paused) {
                        // The .part file keeps what arrived; go on from it once resumed.
                        this.status = Status.PAUSED;
                        this.waitWhilePaused();
                        if (this.cancelRequested) break;
                        this.status = Status.RUNNING;
                    } catch (CancelSignal cancelled) {
                        break;
                    } catch (Throwable throwable) {
                        task.status = Status.FAILED;
                        failed++;
                        this.error = task.pack.name + ": " + throwable.getMessage();
                        Main.LOGGER.warn("The model download of {} failed: {}", task.pack.path, throwable.toString());
                        done = true;
                    }
                }
                if (this.cancelRequested) break;
            }
        } finally {
            this.speedBps = 0L;
            if (this.cancelRequested) {
                this.deletePartials();
                this.status = Status.CANCELLED;
                this.current = "";
            } else if (failed > 0) {
                this.status = Status.FAILED;
            } else {
                this.status = Status.DONE;
                this.current = "";
            }
            if (finished > 0 && this.onDone != null && !this.cancelRequested) {
                try {
                    this.onDone.run();
                } catch (Throwable throwable) {
                    Main.LOGGER.warn("The model download completion hook failed: {}", throwable.toString());
                }
            }
        }
    }

    private void waitWhilePaused() {
        synchronized (this.lock) {
            if (this.pauseRequested && !this.cancelRequested) this.status = Status.PAUSED;
            while (this.pauseRequested && !this.cancelRequested) {
                try {
                    this.lock.wait();
                } catch (InterruptedException exception) {
                    Thread.currentThread().interrupt();
                    return;
                }
            }
        }
    }

    private void download(Task task) throws IOException {
        Path part = partOf(task.dest);
        Path parent = task.dest.getParent();
        if (parent != null) Files.createDirectories(parent);
        if (task.pack.size > MAX_PACK) throw new IOException("the pack is too big");
        if (Files.isRegularFile(task.dest) && task.pack.size > 0 && Files.size(task.dest) == task.pack.size) {
            this.currentDone = task.pack.size;
            return;
        }
        long offset = partLength(part);
        long need = Math.max(0L, task.pack.size - offset);
        if (parent != null && Files.getFileStore(parent).getUsableSpace() < need + RESERVE_BYTES) throw new IOException("Not enough disk space (need " + formatBytes(need + RESERVE_BYTES) + ")");
        if (!allowedUrl(task.pack.url)) throw new IOException("only https downloads are allowed");

        HttpURLConnection connection = (HttpURLConnection)URI.create(task.pack.url).toURL().openConnection();
        connection.setConnectTimeout(15000);
        connection.setReadTimeout(30000);
        connection.setInstanceFollowRedirects(true);
        connection.setRequestProperty("User-Agent", "sexmod-model-downloader");
        if (offset > 0L) connection.setRequestProperty("Range", "bytes=" + offset + "-");
        int code;
        try {
            code = connection.getResponseCode();
        } catch (IOException exception) {
            connection.disconnect();
            throw exception;
        }
        boolean append;
        if (code == 206 && offset > 0L) {
            append = true;
        } else if (code == 200) {
            append = false;
            offset = 0L;
        } else if (code == 416 && offset > 0L && partLength(part) >= task.pack.size) {
            connection.disconnect();
            finishPart(part, task.dest);
            return;
        } else {
            connection.disconnect();
            throw new IOException("HTTP " + code + " for " + task.pack.name);
        }

        long written = offset;
        long speedTime = System.currentTimeMillis();
        long speedBytes = written;
        long limit = task.pack.size > 0 ? task.pack.size + 1024L * 1024L : MAX_PACK;
        try (InputStream in = new BufferedInputStream(connection.getInputStream(), BUFFER);
                OutputStream out = Files.newOutputStream(part, StandardOpenOption.CREATE, append ? StandardOpenOption.APPEND : StandardOpenOption.TRUNCATE_EXISTING, StandardOpenOption.WRITE)) {
            byte[] buffer = new byte[BUFFER];
            int read;
            while ((read = in.read(buffer)) > 0) {
                out.write(buffer, 0, read);
                written += read;
                if (written > limit) throw new IOException("the file is bigger than the list says");
                this.currentDone = written;
                this.doneBytes = this.baseDone + written;
                long now = System.currentTimeMillis();
                if (now - speedTime >= 500L) {
                    this.speedBps = Math.max(0L, (written - speedBytes) * 1000L / Math.max(1L, now - speedTime));
                    speedTime = now;
                    speedBytes = written;
                }
                if (this.cancelRequested) throw new CancelSignal();
                if (this.pauseRequested) throw new PauseSignal();
            }
        } finally {
            connection.disconnect();
        }
        if (task.pack.size > 0L && partLength(part) < task.pack.size) throw new IOException("Incomplete download (" + partLength(part) + "/" + task.pack.size + ")");
        finishPart(part, task.dest);
    }

    /** https only; a plain http address is accepted for the machine itself, which is what the tests serve from. */
    static boolean allowedUrl(String url) {
        String lower = url.toLowerCase(Locale.ROOT);
        return lower.startsWith("https://") || lower.startsWith("http://127.0.0.1") || lower.startsWith("http://localhost");
    }

    private static void finishPart(Path part, Path dest) throws IOException {
        Files.move(part, dest, StandardCopyOption.REPLACE_EXISTING);
    }

    /** Removes every unfinished .part file (cancel). Finished packs are kept. */
    private void deletePartials() {
        for (Task task : this.tasks) {
            if (task.status != Status.DONE) {
                try {
                    Files.deleteIfExists(partOf(task.dest));
                } catch (IOException ignored) {
                    // best effort
                }
            }
        }
    }

    static Path partOf(Path dest) {
        return dest.resolveSibling(dest.getFileName() + ".part");
    }

    /** Maps an archive path under the target root, rejecting anything that would leave it. */
    static Path destFor(Path root, String archivePath) throws IOException {
        Path base = root.toAbsolutePath().normalize();
        Path dest = base.resolve(archivePath).normalize();
        if (!dest.startsWith(base) || dest.equals(base)) throw new IOException("unsafe archive path: " + archivePath);
        return dest;
    }

    private static long partLength(Path part) {
        try {
            return Files.isRegularFile(part) ? Files.size(part) : 0L;
        } catch (IOException exception) {
            return 0L;
        }
    }

    public static String formatBytes(long bytes) {
        if (bytes < 1024L) return bytes + " B";
        if (bytes < 1024L * 1024L) return String.format(Locale.ROOT, "%.1f KB", bytes / 1024.0);
        if (bytes < 1024L * 1024L * 1024L) return String.format(Locale.ROOT, "%.1f MB", bytes / (1024.0 * 1024.0));
        return String.format(Locale.ROOT, "%.2f GB", bytes / (1024.0 * 1024.0 * 1024.0));
    }
}
