package course.threadEx;

public class Ex1 {
    static void main() throws InterruptedException {
        final Thread t = new Thread(() -> System.out.println("Hello from thread"));
        t.start();

        t.join();
    }
}
