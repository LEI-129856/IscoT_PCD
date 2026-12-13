package iscot.client;

import iscot.client.gui.LightIcon;
import iscot.enums.Areas;
import iscot.enums.Status;
import iscot.enums.Subscription;
import iscot.enums.Type;
import iscot.events.AreaLightingOrderEvent;
import iscot.events.Event;
import iscot.events.HighLevelOrderEvent;
import iscot.events.ReceptionConfirmationMessage;

import javax.swing.*;
import java.awt.*;
import java.io.IOException;
import java.net.UnknownHostException;

public class Light {

	/**
	 *
	 * @param server address and port
	 * @param roomName: string
	 * @throws IOException
	 * @throws UnknownHostException
	 * @throws NumberFormatException
	 * @throws InterruptedException
	 * @throws ClassNotFoundException
	 */

	// Guardada num campo para a ligação não ser "limpa" (e fechada) quando o main termina
	private static ServerConnection ligacao;

	public static void main(String[] args) throws NumberFormatException, UnknownHostException, IOException, InterruptedException, ClassNotFoundException {
		if(args.length!=4) {
			System.err.println("Deveria ser: Light IP PORTO Área Tipo");
		}

		else if (!ClientArgs.tipoValido(args[3], Type.ACTUATOR)) {
			System.err.println("Este programa é um " + Type.ACTUATOR + ", não um " + args[3] + ".");
		}

		else {
			Areas area=Areas.valueOf(args[2]);
			String tipo = args[3];

			// Ligar ao servidor e registar (fase 4)
			try {
				ligacao = ServerConnection.ligar(args[0], Integer.parseInt(args[1]), area, tipo, Subscription.LIGHT_ORDERS);
			} catch (IOException e) {
				System.err.println("Não foi possível ligar ao servidor: " + e.getMessage());
				return;
			}
			System.out.println("Registado com o ID " + ligacao.getDeviceId());

			JFrame janela = new JFrame("Lâmpada em "+ area + " [" + ligacao.getDeviceId() + "]");
			janela.setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);


			// Criar os componentes gráficos
			JPanel painel=new JPanel();
			painel.setLayout(new BorderLayout());
			LightIcon lampada = new LightIcon();
			painel.add(lampada,BorderLayout.CENTER);

			JTextArea historico = new JTextArea(5, 25);// caixa de texto com 5 linhas por 25 colunas
			historico.setEditable(false); // o utilizador só lê, não escreve
			painel.add(new JScrollPane(historico), BorderLayout.SOUTH); // com scroll, por baixo do ícone

			janela.setContentPane(painel);
			janela.setLocation(50, 50);
			janela.setMinimumSize(janela.getSize());
			janela.pack();
			janela.setVisible(true);

			// Fase 8: depois de cada ordem, confirma ao servidor se a executou (OK) ou não (NOK).
			ligacao.iniciarRececao(evento -> {
				Status estado;
				if (evento instanceof AreaLightingOrderEvent) {
					try {
						aplicarOrdem(lampada, historico, (AreaLightingOrderEvent) evento);
						estado = Status.OK;
					} catch (RuntimeException e) {
						System.err.println("Erro ao executar " + evento + ": " + e.getMessage());
						estado = Status.NOK;
					}
				} else {
					System.out.println("Ignorado evento inesperado: " + evento);
					estado = Status.NOK;
				}
				if (evento instanceof HighLevelOrderEvent) {
					confirmar(evento, estado);
				}
			});

			/* Fase 3: ordens criadas à mão, a simular as que vão chegar do servidor
			String decisorTeste = "DecisorTeste"; // no sistema final, quem cria as ordens é um decisor
			Thread.sleep(3000);
			aplicarOrdem(lampada, historico, new AreaLightingOrderEvent(decisorTeste, area, true, 80));
			Thread.sleep(3000);
			aplicarOrdem(lampada, historico, new AreaLightingOrderEvent(decisorTeste, area, true, 30));
			Thread.sleep(3000);
			aplicarOrdem(lampada, historico, new AreaLightingOrderEvent(decisorTeste, area, false, 0));*/
		}
	}

	/**
	 * Executa uma ordem de iluminação: muda o ícone e regista a ação no histórico.
	 * Na fase 3 é chamado pelo main com ordens de teste; na fase 5 vai ser chamado
	 * pela thread que recebe as ordens do servidor.
	 */
	private static void aplicarOrdem(LightIcon lampada, JTextArea historico, AreaLightingOrderEvent ordem) {
		// 1. Mudar o ícone de acordo com a ordem
		lampada.setLigada(ordem.isOn());
		lampada.setIntensidade(ordem.getIntensity());

		// 2. Montar a linha do histórico: "Lâmpada ligada (80%) - HH:MM:SS"
		String linha;
		if (ordem.isOn()) {
			linha = "Lâmpada ligada (" + ordem.getIntensity() + "%) - " + ordem.getFormattedTime();
		} else {
			linha = "Lâmpada desligada - " + ordem.getFormattedTime();
		}

		// 3. Acrescentar ao histórico na thread do Swing (EDT)
		SwingUtilities.invokeLater(() -> historico.append(linha + "\n"));
	}

	/** Fase 8: envia ao servidor a confirmação de execução da ordem. */
	private static void confirmar(Event ordem, Status estado) {
		try {
			ligacao.enviar(new ReceptionConfirmationMessage(ligacao.getDeviceId(), ordem.getArea(), ordem.getId(), estado));
		} catch (IOException e) {
			System.err.println("Não foi possível enviar a confirmação: " + e.getMessage());
		}
	}
}
