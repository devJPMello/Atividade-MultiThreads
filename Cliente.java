import java.io.*;
import java.net.*;
import java.util.Scanner;

public class Cliente {

    private static final String HOST = "127.0.0.1";
    private static final int PORT = 5000;

    public static void main(String[] args) throws IOException {
        String host = (args.length >= 1) ? args[0] : HOST;
        int port  = (args.length >= 2) ? Integer.parseInt(args[1]) : PORT;

        try (
            Socket socket = new Socket(host, port);
            BufferedReader entrada = new BufferedReader(
                    new InputStreamReader(socket.getInputStream(), "UTF-8"));
            PrintWriter saida = new PrintWriter(
                    new OutputStreamWriter(socket.getOutputStream(), "UTF-8"), true);
            Scanner teclado = new Scanner(System.in)
        ) {
            System.out.println("Conectado a " + host + ":" + port);
            System.out.print("Seu nome: ");
            String nome = teclado.hasNextLine() ? teclado.nextLine().strip() : "Anonimo";
            if (nome.isEmpty()) nome = "Anonimo";
            saida.println(nome);

            System.out.println("Olá, " + nome + "! Digite expressões (ex: 2 + 3, 10/2). Comandos: sair | quit\n");

            while (true) {
                System.out.print("> ");
                if (!teclado.hasNextLine()) break;

                String linha = teclado.nextLine().strip();
                if (linha.isEmpty()) continue;

                saida.println(linha);

                String resposta = entrada.readLine();
                if (resposta == null) {
                    System.out.println("Servidor fechou a conexão.");
                    break;
                }
                System.out.println(resposta);

                if (linha.equalsIgnoreCase("sair") ||
                    linha.equalsIgnoreCase("quit") ||
                    linha.equalsIgnoreCase("exit")) {
                    break;
                }
            }
        } catch (ConnectException e) {
            System.err.println("Não foi possível conectar em " + host + ":" + port +
                               ". O servidor está rodando?");
        }

        System.out.println("Conexão encerrada.");
    }
}
