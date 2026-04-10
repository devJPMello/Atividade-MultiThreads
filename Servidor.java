import java.io.*;
import java.net.*;

public class Servidor {

    private static final String HOST = "0.0.0.0";
    private static final int PORT = 5000;

    public static void main(String[] args) {
        System.out.println("Servidor escutando em " + HOST + ":" + PORT);
        System.out.println("Aguardando clientes... (Ctrl+C para encerrar)");

        try (ServerSocket serverSocket = new ServerSocket(PORT, 50, InetAddress.getByName(HOST))) {
            serverSocket.setReuseAddress(true);

            while (true) {
                Socket clienteSocket = serverSocket.accept();
                Thread t = new Thread(new TratarCliente(clienteSocket));
                t.setDaemon(true);
                t.start();
            }
        } catch (IOException e) {
            System.err.println("Erro no servidor: " + e.getMessage());
        }
    }

    static synchronized void log(String mensagem) {
        System.out.println(mensagem);
    }

    // -------------------------------------------------------------------------
    // Runnable: atende um cliente em sua própria thread
    // -------------------------------------------------------------------------
    static class TratarCliente implements Runnable {

        private final Socket socket;

        TratarCliente(Socket socket) {
            this.socket = socket;
        }

        @Override
        public void run() {
            String endereco = socket.getRemoteSocketAddress().toString();
            String nome = endereco;

            try (
                BufferedReader entrada = new BufferedReader(
                        new InputStreamReader(socket.getInputStream(), "UTF-8"));
                PrintWriter saida = new PrintWriter(
                        new OutputStreamWriter(socket.getOutputStream(), "UTF-8"), true)
            ) {
                // Primeira mensagem é o nome do cliente
                String primeiraMensagem = entrada.readLine();
                if (primeiraMensagem == null) return;
                nome = primeiraMensagem.strip();

                log("[+] Conectado: " + nome + " (" + endereco + ")");

                String linha;
                while ((linha = entrada.readLine()) != null) {
                    linha = linha.strip();
                    if (linha.isEmpty()) continue;

                    if (linha.equalsIgnoreCase("sair") ||
                        linha.equalsIgnoreCase("quit") ||
                        linha.equalsIgnoreCase("exit")) {
                        saida.println("Até logo.");
                        break;
                    }

                    try {
                        double resultado = Avaliador.avaliar(linha);
                        String resposta;
                        if (resultado == Math.floor(resultado) && !Double.isInfinite(resultado)) {
                            resposta = String.valueOf((long) resultado);
                        } else {
                            resposta = String.valueOf(resultado);
                        }
                        saida.println(resposta);
                        log(String.format("[%s] %s = %s", nome, linha, resposta));
                    } catch (ArithmeticException | IllegalArgumentException e) {
                        saida.println("ERRO: " + e.getMessage());
                        log(String.format("[%s] %s => ERRO: %s", nome, linha, e.getMessage()));
                    }
                }
            } catch (IOException e) {
                // cliente desconectou abruptamente
            } finally {
                try { socket.close(); } catch (IOException ignored) {}
                log("[-] Desconectado: " + nome + " (" + endereco + ")");
            }
        }
    }

    // -------------------------------------------------------------------------
    // Avaliador de expressões aritméticas (recursive descent parser)
    // Suporta: +  -  *  /  ^  ( )  números inteiros e decimais  unário -
    // -------------------------------------------------------------------------
    static class Avaliador {

        private final String expr;
        private int pos;

        private Avaliador(String expr) {
            this.expr = expr;
            this.pos = 0;
        }

        static double avaliar(String expressao) {
            String limpa = expressao.strip();
            if (limpa.isEmpty()) throw new IllegalArgumentException("Expressão vazia");
            Avaliador av = new Avaliador(limpa);
            double resultado = av.parseExpressao();
            av.ignorarEspacos();
            if (av.pos < av.expr.length()) {
                throw new IllegalArgumentException("Caractere inesperado: " + av.expr.charAt(av.pos));
            }
            return resultado;
        }

        // expr := termo (('+' | '-') termo)*
        private double parseExpressao() {
            double resultado = parseTermo();
            ignorarEspacos();
            while (pos < expr.length() && (expr.charAt(pos) == '+' || expr.charAt(pos) == '-')) {
                char op = expr.charAt(pos++);
                double direito = parseTermo();
                resultado = (op == '+') ? resultado + direito : resultado - direito;
                ignorarEspacos();
            }
            return resultado;
        }

        // termo := fator (('*' | '/') fator)*
        private double parseTermo() {
            double resultado = parsePotencia();
            ignorarEspacos();
            while (pos < expr.length() && (expr.charAt(pos) == '*' || expr.charAt(pos) == '/')) {
                char op = expr.charAt(pos++);
                double direito = parsePotencia();
                if (op == '/') {
                    if (direito == 0) throw new ArithmeticException("Divisão por zero");
                    resultado = resultado / direito;
                } else {
                    resultado = resultado * direito;
                }
                ignorarEspacos();
            }
            return resultado;
        }

        // potencia := unario ('^' unario)*   (associatividade direita)
        private double parsePotencia() {
            double base = parseUnario();
            ignorarEspacos();
            if (pos < expr.length() && expr.charAt(pos) == '^') {
                pos++;
                double exp = parsePotencia();
                return Math.pow(base, exp);
            }
            return base;
        }

        // unario := '-' unario | primario
        private double parseUnario() {
            ignorarEspacos();
            if (pos < expr.length() && expr.charAt(pos) == '-') {
                pos++;
                return -parseUnario();
            }
            if (pos < expr.length() && expr.charAt(pos) == '+') {
                pos++;
                return parseUnario();
            }
            return parsePrimario();
        }

        // primario := numero | '(' expr ')'
        private double parsePrimario() {
            ignorarEspacos();
            if (pos < expr.length() && expr.charAt(pos) == '(') {
                pos++; // consome '('
                double valor = parseExpressao();
                ignorarEspacos();
                if (pos >= expr.length() || expr.charAt(pos) != ')') {
                    throw new IllegalArgumentException("Parêntese ')' esperado");
                }
                pos++; // consome ')'
                return valor;
            }
            return parseNumero();
        }

        private double parseNumero() {
            ignorarEspacos();
            int inicio = pos;
            if (pos < expr.length() && expr.charAt(pos) == '-') pos++;
            while (pos < expr.length() && Character.isDigit(expr.charAt(pos))) pos++;
            if (pos < expr.length() && expr.charAt(pos) == '.') {
                pos++;
                while (pos < expr.length() && Character.isDigit(expr.charAt(pos))) pos++;
            }
            if (pos == inicio) {
                throw new IllegalArgumentException(
                    "Número esperado na posição " + pos +
                    (pos < expr.length() ? " (encontrado: '" + expr.charAt(pos) + "')" : "")
                );
            }
            try {
                return Double.parseDouble(expr.substring(inicio, pos));
            } catch (NumberFormatException e) {
                throw new IllegalArgumentException("Número inválido: " + expr.substring(inicio, pos));
            }
        }

        private void ignorarEspacos() {
            while (pos < expr.length() && expr.charAt(pos) == ' ') pos++;
        }
    }
}
