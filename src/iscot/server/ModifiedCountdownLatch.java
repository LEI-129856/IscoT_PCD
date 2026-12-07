package iscot.server;

public class ModifiedCountdownLatch {

    private int count;

    public ModifiedCountdownLatch(int count) {
        this.count = count;
    }

    public synchronized void countdown() {
        if (count > 0) {
            count--;
            if (count == 0) {
                notifyAll();
            }
        }
    }

    public synchronized void await(int waitPeriod) throws InterruptedException {
        long fim = System.nanoTime() + waitPeriod * 1_000_000L;
        while (count > 0) {
            long restoMs = (fim - System.nanoTime()) / 1_000_000L;
            if (restoMs <= 0) {
                return; // timeout
            }
            wait(restoMs);
        }
    }

    public synchronized int getCount() {
        return count;
    }
}