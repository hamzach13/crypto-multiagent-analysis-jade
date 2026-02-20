package lesagents;

import jade.core.AID;

import jade.core.Agent;
import jade.core.behaviours.CyclicBehaviour;
import jade.core.behaviours.OneShotBehaviour;
import jade.domain.DFService;
import jade.domain.FIPAException;
import jade.domain.FIPAAgentManagement.DFAgentDescription;
import jade.domain.FIPAAgentManagement.ServiceDescription;
import jade.lang.acl.ACLMessage;
import jade.lang.acl.MessageTemplate;
import jade.lang.acl.UnreadableException;
import java.io.Serializable;
import java.util.*;

public class VolatilityAnalysisAgent extends Agent {

	// Mapa para almacenar los datos agregados por moneda
	private final Map<String, Map<String, Double>> allData = new HashMap<>();

	@Override
	protected void setup() {
		// Registrar el agente en el DF
        try {
            DFAgentDescription dfd = new DFAgentDescription();
            dfd.setName(getAID());
            ServiceDescription sd = new ServiceDescription();
            sd.setType("analysis"); 
            sd.setName("volatility"); 
            dfd.addServices(sd);
            DFService.register(this, dfd);
        } catch (FIPAException e) {
            e.printStackTrace();
        }

	    System.out.println(getLocalName() + " is ready to analyze volatility...");

	    // Comportamiento ciclico para recibir preguntas del agente de visualizacion
        addBehaviour(new OneShotBehaviour() {
	        public void action() {
	            ACLMessage msg = blockingReceive(MessageTemplate.and(
	                MessageTemplate.MatchOntology("question-request"),
	                MessageTemplate.MatchPerformative(ACLMessage.REQUEST)
	            ));

	            if (msg != null) {
	                    System.out.println(getLocalName() + " received trigger from VisualizationAgent.");

	                    //iniciar el comportamiento de solicitud de datos
	                    addBehaviour(new OneShotBehaviour() {
	                        public void action() {
	                            try {
	                                // Buscar al agente que ofrece datos de criptomonedas
	                                DFAgentDescription template = new DFAgentDescription();
	                                ServiceDescription sd = new ServiceDescription();
	                                sd.setType("crypto-data");
	                                template.addServices(sd);

	                                DFAgentDescription[] result = DFService.search(myAgent, template);
	                                if (result.length > 0) {
	                                    AID scraper = result[0].getName();
	                                    String[] coins = {"bitcoin", "ethereum", "solana"};

	                                    // Enviar una solicitud de datos para cada moneda
	                                    for (String coin : coins) {
	                                        ACLMessage req = new ACLMessage(ACLMessage.REQUEST);
	                                        req.addReceiver(scraper);
	                                        req.setOntology("crypto-data");
	                                        req.setContent(coin);
	                                        send(req);
	                                      
	                                        System.out.println(getLocalName() + " requested data for " + coin);
	                                       
	                                    }
	                                } else {
	                                    System.out.println("No ScraperAgent found.");
	                                }
	                            } catch (Exception e) {
	                                e.printStackTrace();
	                            }
	                        }
	                    });
	                
	            } else {
	                block(); // Esperar si no hay mensajes
	            }
	        }
	    });

	    // Comportamiento para recibir datos del ScraperAgent
        addBehaviour(new CyclicBehaviour() {
	        @Override
	        public void action() {
	        	MessageTemplate mt = MessageTemplate.and(
                        MessageTemplate.MatchOntology("crypto-data"),
                        MessageTemplate.MatchPerformative(ACLMessage.INFORM)
                    );
                ACLMessage msg = receive(mt);
	            if (msg != null) {
	                try {
	                    // Deserializar la lista de datos de criptomonedas recibida
	                    List<CryptoData> data = (List<CryptoData>) msg.getContentObject();
	                    process(data); // Procesar los datos
	                } catch (UnreadableException e) {
	                    e.printStackTrace();
	                }
	            } else {
	                block(); // Esperar si no hay mensajes validos
	            }
	        }
	    });
	}

	// Metodo para procesar la lista de datos recibida
    private void process(List<CryptoData> dataList) {
        if (dataList.isEmpty()) return;

        String coin = dataList.get(0).coin;

        // Agrupar volatilidades por dia de la semana
        Map<String, List<Double>> weekdayVolMap = new HashMap<>();
        for (CryptoData d : dataList) {
            weekdayVolMap.computeIfAbsent(d.getWeekday(), k -> new ArrayList<>()).add(d.getVolatility());
        }

        // Calcular el promedio de volatilidad por dia
        Map<String, Double> avgVolMap = new HashMap<>();
        for (Map.Entry<String, List<Double>> entry : weekdayVolMap.entrySet()) {
            double avg = entry.getValue().stream().mapToDouble(x -> x).average().orElse(0.0);
            avgVolMap.put(entry.getKey(), avg);
        }

        // Guardar los resultados en el mapa global
        allData.put(coin, avgVolMap);

        // Ordenar los dias por nivel de volatilidad
        List<Map.Entry<String, Double>> sorted = new ArrayList<>(avgVolMap.entrySet());
        sorted.sort((a, b) -> Double.compare(b.getValue(), a.getValue())); // orden descendente

        if (!sorted.isEmpty()) {
            String most = sorted.get(0).getKey();
            String second = sorted.size() > 1 ? sorted.get(1).getKey() : "N/A";
            String least = sorted.get(sorted.size() - 1).getKey();

            // Crear un resumen en lenguaje natural
            StringBuilder summary = new StringBuilder();
            summary.append("Volatility summary for ").append(coin).append(":\n");
            summary.append(most).append(" is the most volatile day on average.\n");
            summary.append(second).append(" also shows high volatility (2nd highest).\n");
            summary.append(least).append(" is the calmest day.\n");
            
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
                        System.out.println("Sent volatility summary to VisualizationAgent");
                    } catch (Exception e) {
                        e.printStackTrace();
                    }
                    
                    // Enviar el grafico si hay datos de las 3 monedas
                    if (allData.size() == 3) {
                        try {
                            ACLMessage chartDataMsg = new ACLMessage(ACLMessage.INFORM);
                            chartDataMsg.setOntology("volatility-chart-data");
                            chartDataMsg.setContentObject((Serializable) allData);
                            chartDataMsg.addReceiver(visualizationAgent);
                            send(chartDataMsg);
                            System.out.println("Sent volatility chart data to VisualizationAgent");
                            doDelete(); //You can ask the question once
                        } catch (Exception e) {
                            e.printStackTrace();
                        }
                    }

                } else {
                    System.out.println("No VisualizationAgent found.");
                }
            } catch (Exception e) {
                e.printStackTrace();
            }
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
        System.out.println(getLocalName() + " is being deleted. Volatility analysis terminated.");
    }


}
