package lesagents;

import jade.core.Agent;

import jade.core.AID;
import jade.core.behaviours.*;
import jade.domain.DFService;
import jade.domain.FIPAAgentManagement.*;
import jade.lang.acl.ACLMessage;
import jade.lang.acl.MessageTemplate;
import jade.domain.FIPAException;

import java.io.IOException;
import java.io.Serializable;
import java.util.*;

public class PerformanceAnalysisAgent extends Agent {

    // Mapa que almacena el crecimiento de cada criptomoneda
    private final Map<String, Double> growthMap = new HashMap<>();

    @Override
    protected void setup() {
        System.out.println(getLocalName() + "ready to analyze performance...");

        // Registro del agente en el DF
        DFAgentDescription dfd = new DFAgentDescription();
        dfd.setName(getAID());
        ServiceDescription sd = new ServiceDescription();
        sd.setType("analysis");
        sd.setName("performance");
        dfd.addServices(sd);

        try {
            DFService.register(this, dfd);
        } catch (FIPAException e) {
            e.printStackTrace();
        }

        // Comportamiento para recibir una pregunta del agente de visualizacion
        addBehaviour(new OneShotBehaviour() {
            public void action() {
                MessageTemplate mt = MessageTemplate.and(
                    MessageTemplate.MatchOntology("question-request"),
                    MessageTemplate.MatchPerformative(ACLMessage.REQUEST)
                );
                ACLMessage msg = blockingReceive(mt);

                if (msg != null) {
                	addBehaviour(new RequestScrapingBehaviour());
                } else {
                    block();
                }
            }
        });

        // Comportamiento para recibir los datos de scraping
        addBehaviour(new CyclicBehaviour() {
            public void action() {
            	MessageTemplate mt = MessageTemplate.and(
                        MessageTemplate.MatchOntology("crypto-data"),
                        MessageTemplate.MatchPerformative(ACLMessage.INFORM)
                    );
                ACLMessage msg = receive(mt);

                if (msg != null) {
                    try {
                        @SuppressWarnings("unchecked")
                        List<CryptoData> dataList = (List<CryptoData>) msg.getContentObject();
                        process(dataList); // Procesar los datos recibidos
                    } catch (Exception e) {
                        e.printStackTrace();
                    }
                } else {
                    block();// Esperar si no hay mensajes
                }
            }
        });
    }

    // Comportamiento para solicitar datos al agente scraper
    private class RequestScrapingBehaviour extends OneShotBehaviour {
        public void action() {
            try {
                // Buscar al agente scraper en el DF
                DFAgentDescription template = new DFAgentDescription();
                ServiceDescription sd = new ServiceDescription();
                sd.setType("crypto-data");
                template.addServices(sd);

                DFAgentDescription[] result = DFService.search(myAgent, template);
                if (result.length > 0) {
                    AID scraper = result[0].getName();
                    String[] coins = {"bitcoin", "ethereum", "solana"};

                    // Enviar una solicitud por cada moneda
                    for (String coin : coins) {
                        ACLMessage req = new ACLMessage(ACLMessage.REQUEST);
                        req.addReceiver(scraper);
                        req.setOntology("crypto-data");
                        req.setContent(coin);
                        send(req);
                        System.out.println("Requested data for " + coin);
                    }
                }else {
                    System.out.println("No ScraperAgent found.");
                }
            } catch (Exception e) {
                e.printStackTrace();
            }
        }
    }

    // Metodo para calcular el crecimiento de cada criptomoneda
    private void process(List<CryptoData> dataList) {
        if (dataList == null || dataList.isEmpty()) return;

        // Obtener el nombre de la moneda y los precios de apertura y cierre
        String coin = dataList.get(0).coin;
        double open = dataList.get(0).getOpen();
        double close = dataList.get(dataList.size() - 1).getClose();

        // Calcular el crecimiento
        double growth = (close - open) / open;
        growthMap.put(coin, growth);
        

        // Si ya se han recibido los datos de las tres monedas
        if (growthMap.size() == 3) {
            // Determinar cual es la mejor moneda
            String best = Collections.max(growthMap.entrySet(), Map.Entry.comparingByValue()).getKey();

            // Construir un resumen del rendimiento
            StringBuilder summary = new StringBuilder();
            summary.append("Performance summary:\n");
            for (Map.Entry<String, Double> entry : growthMap.entrySet()) {
                summary.append(" - ").append(entry.getKey().toUpperCase()).append(": ")
                       .append(String.format("%.2f", entry.getValue() * 100)).append("%\n");
            }
            summary.append("Best performer: ").append(best.toUpperCase());
            
            try {
                // Buscar al agente de visualizacion en el DF 
                DFAgentDescription template = new DFAgentDescription();
                ServiceDescription sd = new ServiceDescription();
                sd.setType("visualization");
                template.addServices(sd);

                DFAgentDescription[] result = DFService.search(this, template);
                if (result.length > 0) {
                    AID visualizationAgent = result[0].getName();

                    // Enviar el resumen textual
                    try {
                        ACLMessage reply = new ACLMessage(ACLMessage.INFORM);
                        reply.setOntology("visualization-data");
                        reply.setContentObject(summary.toString());
                        reply.addReceiver(visualizationAgent);
                        send(reply);
                        System.out.println("Sent performance summary to VisualizationAgent");
                    } catch (Exception e) {
                        e.printStackTrace();
                    }

                    // Preparar y enviar los datos para el grafico
                    try {
                    	ACLMessage chartMsg = new ACLMessage(ACLMessage.INFORM);
                        chartMsg.setOntology("performance-chart-data");
                        chartMsg.addReceiver(visualizationAgent);
                        chartMsg.setContentObject((Serializable) growthMap);
                        send(chartMsg);
                        System.out.println("Sent performance chart data to VisualizationAgent");
                        doDelete(); //You are able to ask the question only once
                        
                    } catch (Exception e) {
                        e.printStackTrace();
                    }
                    
                } else {
                    System.out.println("No VisualizationAgent found.");
                }
            } catch (Exception e) {
                e.printStackTrace();
            }
            
            // Limpiar el mapa para la proxima ronda
            growthMap.clear();
        }
    }
    @Override
    protected void takeDown() {
    	 try {
    	        DFService.deregister(this);
    	        System.out.println(getLocalName() + " deregistered from the DF.");
    	    } catch (FIPAException fe) {
    	        fe.printStackTrace();
    	    }
    	 
        System.out.println(getLocalName() + " finished performance analysis and is shutting down.");
    }

}
