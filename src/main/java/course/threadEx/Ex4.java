package course.threadEx;

import java.util.Random;
import java.util.concurrent.Executors;

public class Ex4 {
    public static class Task implements Runnable {

        @Override
        public void run() {
            Random r = new Random();
            var randomInt = r.nextInt(1, 3);
            try {
                Thread.sleep(randomInt * 1000);
                System.out.println(Thread.currentThread().getName());
            } catch (InterruptedException e) {
                throw new RuntimeException(e);
            }
        }
    }

    static void main() {
        var pool = Executors.newFixedThreadPool(2);
        for (int i = 0; i < 5; i++) {
            pool.submit(new Task());
        }
        pool.shutdown();
    }
}
