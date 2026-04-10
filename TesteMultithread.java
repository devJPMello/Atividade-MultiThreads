import java.io.*;
import java.net.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;

/**
 * Simula múltiplos clientes conectando ao servidor simultaneamente.
 * Cada thread envia 1 operação (atribuída pelo seu índice) e verifica a resposta.
 */
public class TesteMultithread {

    private static final String HOST = "127.0.0.1";
    private static final int PORT = 5000;

    // Banco de operações — cada cliente recebe uma delas (índice = id - 1)
    private static final String[][] OPERACOES = {
        {"2 + 3",        "5"},
        {"10 / 2",       "5"},
        {"(4 + 5) * 2", "18"},
        {"2 ^ 8",       "256"},
        {"100 - 37",     "63"},
        {"3 * 3 * 3",   "27"},
        {"(10 + 5) / 3", "5"},
        {"7 ^ 2",        "49"},
        {"50 + 50",     "100"},
        {"9 ^ 2",        "81"},
    };

    private static final AtomicInteger totalEnviados      = new AtomicInteger(0);
    private static final AtomicInteger totalCorretos      = new AtomicInteger(0);
    private static final AtomicInteger totalErros         = new AtomicInteger(0);
    private static final AtomicInteger clientesConcluidos = new AtomicInteger(0);

    public static void main(String[] args) throws InterruptedException {
        int numClientes = (args.length >= 1) ? Integer.parseInt(args[0]) : 10;

        System.out.println("==============================================");
        System.out.println("  Teste de Multithread — Servidor de Cálculo");
        System.out.println("==============================================");
        System.out.printf("Clientes simultâneos : %d%n", numClientes);
        System.out.printf("Operações por cliente: 1%n");
        System.out.printf("Total de operações   : %d%n", numClientes);
        System.out.println("----------------------------------------------\n");

        ExecutorService pool = Executors.newFixedThreadPool(numClientes);
        CountDownLatch inicio = new CountDownLatch(1);
        CountDownLatch fim    = new CountDownLatch(numClientes);
        long tempoInicio = System.currentTimeMillis();

        for (int i = 1; i <= numClientes; i++) {
            final int idCliente = i;
            pool.submit(() -> {
                try {
                    inicio.await();
                    executarCliente(idCliente, fim);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                }
            });
        }

        inicio.countDown();
        fim.await();
        long tempoTotal = System.currentTimeMillis() - tempoInicio;

        pool.shutdown();
        imprimirResumo(numClientes, tempoTotal);
    }

    private static void executarCliente(int id, CountDownLatch fim) {
        String prefixo = String.format("[Cliente %2d]", id);

        // Cada cliente pega a operação correspondente ao seu índice (circular)
        String[] par      = OPERACOES[(id - 1) % OPERACOES.length];
        String expressao  = par[0];
        String esperado   = par[1];

        try (
            Socket socket = new Socket(HOST, PORT);
            BufferedReader entrada = new BufferedReader(
                    new InputStreamReader(socket.getInputStream(), "UTF-8"));
            PrintWriter saida = new PrintWriter(
                    new OutputStreamWriter(socket.getOutputStream(), "UTF-8"), true)
        ) {
            saida.println(prefixo.replaceAll("[\\[\\]]", "").strip()); // envia "Cliente N"
            saida.println(expressao);
            String resposta = entrada.readLine();
            totalEnviados.incrementAndGet();

            if (resposta == null) {
                System.out.printf("%s FALHA (sem resposta) | %s%n", prefixo, expressao);
                totalErros.incrementAndGet();
                return;
            }

            boolean correto = resposta.trim().equals(esperado);
            if (correto) {
                totalCorretos.incrementAndGet();
                System.out.printf("%s OK    | %-20s = %s%n", prefixo, expressao, resposta);
            } else {
                totalErros.incrementAndGet();
                System.out.printf("%s FALHA | %-20s esperado=%s obtido=%s%n",
                        prefixo, expressao, esperado, resposta);
            }

            saida.println("sair");
            entrada.readLine();

        } catch (ConnectException e) {
            System.err.printf("%s ERRO de conexão: servidor rodando em %s:%d?%n", prefixo, HOST, PORT);
            totalErros.incrementAndGet();
        } catch (IOException e) {
            System.err.printf("%s ERRO de I/O: %s%n", prefixo, e.getMessage());
            totalErros.incrementAndGet();
        } finally {
            clientesConcluidos.incrementAndGet();
            fim.countDown();
        }
    }

    private static void imprimirResumo(int numClientes, long tempoMs) {
        int enviados = totalEnviados.get();
        int corretos = totalCorretos.get();
        int erros    = totalErros.get();
        double taxa  = enviados > 0 ? (corretos * 100.0 / enviados) : 0;

        System.out.println("\n==============================================");
        System.out.println("               RESUMO DO TESTE");
        System.out.println("==============================================");
        System.out.printf("Clientes concluídos : %d / %d%n", clientesConcluidos.get(), numClientes);
        System.out.printf("Total enviados      : %d%n", enviados);
        System.out.printf("Corretos            : %d%n", corretos);
        System.out.printf("Erros               : %d%n", erros);
        System.out.printf("Taxa de acerto      : %.1f%%%n", taxa);
        System.out.printf("Tempo total         : %d ms%n", tempoMs);
        System.out.println("----------------------------------------------");
        System.out.println(erros == 0 ? "RESULTADO: TODOS OS TESTES PASSARAM!" 
                                      : "RESULTADO: ALGUNS TESTES FALHARAM!");
        System.out.println("==============================================");
    }
}
