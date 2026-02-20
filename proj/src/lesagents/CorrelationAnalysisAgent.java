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

public class CorrelationAnalysisAgent extends Agent {

    // Almacena los datos de cada criptomoneda
    private final Map<String, List<CryptoData>> allData = new HashMap<>();
    // Lista de criptomonedas esperadas
    private final Set<String> expectedCoins = new HashSet<>(Arrays.asList("bitcoin", "ethereum", "solana"));

    @Override
    protected void setup() {
        // Registro del agente en el DF
        try {
            DFAgentDescription dfd = new DFAgentDescription();
            dfd.setName(getAID());
            ServiceDescription sd = new ServiceDescription();
            sd.setType("analysis");
            sd.setName("correlation");
            dfd.addServices(sd);
            DFService.register(this, dfd);
        } catch (FIPAException e) {
            e.printStackTrace();
        }

        System.out.println(getLocalName() + " is ready to analyze correlation...");

        // Comportamiento que maneja la peticion del agente de visualizacion
        addBehaviour(new OneShotBehaviour() {
            public void action() {
                ACLMessage msg = blockingReceive(MessageTemplate.and(
                        MessageTemplate.MatchOntology("question-request"),
                        MessageTemplate.MatchPerformative(ACLMessage.REQUEST)
                ));

                if (msg != null) {
                        addBehaviour(new OneShotBehaviour() {
                            public void action() {
                                try {
                                    // Buscar al agente que proporciona los datos de cripto
                                    DFAgentDescription template = new DFAgentDescription();
                                    ServiceDescription sd = new ServiceDescription();
                                    sd.setType("crypto-data");
                                    template.addServices(sd);

                                    DFAgentDescription[] result = DFService.search(myAgent, template);
                                    if (result.length > 0) {
                                        AID scraper = result[0].getName();
                                        // Solicitar datos para cada criptomoneda esperada
                                        for (String coin : expectedCoins) {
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

        // Comportamiento que recibe los datos y realiza el analisis de correlacion
        addBehaviour(new CyclicBehaviour() {
            public void action() {
            	MessageTemplate mt = MessageTemplate.and(
                        MessageTemplate.MatchOntology("crypto-data"),
                        MessageTemplate.MatchPerformative(ACLMessage.INFORM)
                    );
                ACLMessage msg = receive(mt);
                if (msg != null) {
                    try {
                        // Obtener datos enviados por el ScraperAgent
                        List<CryptoData> data = (List<CryptoData>) msg.getContentObject();
                        String coin = data.get(0).coin;
                        allData.put(coin.toLowerCase(), data);

                        // Una vez que se reciban todas las criptos esperadas, calcular correlaciones
                        if (allData.keySet().containsAll(expectedCoins)) {
                            sendCorrelationSummary();
                        }
                    } catch (UnreadableException e) {
                        e.printStackTrace();
                    }
                } else {
                    block(); // Esperar si no hay mensajes relevantes
                }
            }
        });
    }

    // Enviar resumen de correlaciones al agente de visualizacion
    private void sendCorrelationSummary() {
        StringBuilder summary = new StringBuilder();
        for (String coin : expectedCoins) {
            List<CryptoData> dataList = allData.get(coin);
            List<Double> volumeList = new ArrayList<>();
            List<Double> volatilityList = new ArrayList<>();

            for (CryptoData d : dataList) {
                volumeList.add(d.getVolume());
                volatilityList.add(d.getVolatility());
            }

            double corr = computePearsonCorrelation(volumeList, volatilityList);
            String strength = correlationStrength(corr);
            summary.append(String.format("%s: Correlation between volume and volatility is %.2f (%s).\n",
                    coin.substring(0, 1).toUpperCase() + coin.substring(1),
                    corr, strength));
        }
        
        // Preparar datos para grafico de dispersion
        Map<String, List<double[]>> scatterData = new HashMap<>();

        for (String coin : expectedCoins) {
            List<CryptoData> dataList = allData.get(coin);
            List<double[]> points = new ArrayList<>();

            for (CryptoData d : dataList) {
                points.add(new double[]{d.getVolume(), d.getVolatility()});
            }

            scatterData.put(coin, points);
        }
        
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
                    System.out.println("Sent correlation summary to VisualizationAgent");
                } catch (Exception e) {
                    e.printStackTrace();
                }

                // Enviar los datos para el grafico
                try {
                	ACLMessage chartMsg = new ACLMessage(ACLMessage.INFORM);
                    chartMsg.setOntology("correlation-chart-data");
                    chartMsg.addReceiver(visualizationAgent);
                    chartMsg.setContentObject((Serializable) scatterData);
                    send(chartMsg);
                    System.out.println("Sent correlation chart data to VisualizationAgent");
                    doDelete(); //You can ask the question once
                    
                } catch (Exception e) {
                    e.printStackTrace();
                }
                
            } else {
                System.out.println("No VisualizationAgent found.");
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
        


       
    }

    // Calcular la correlacion de Pearson entre dos listas
    private double computePearsonCorrelation(List<Double> x, List<Double> y) {
        int n = x.size();
        if (n == 0 || n != y.size()) return 0.0;

        double sumX = 0, sumY = 0, sumXY = 0, sumX2 = 0, sumY2 = 0;
        for (int i = 0; i < n; i++) {
            double xi = x.get(i);
            double yi = y.get(i);
            sumX += xi;
            sumY += yi;
            sumXY += xi * yi;
            sumX2 += xi * xi;
            sumY2 += yi * yi;
        }

        double numerator = n * sumXY - sumX * sumY;
        double denominator = Math.sqrt((n * sumX2 - sumX * sumX) * (n * sumY2 - sumY * sumY));
        return denominator == 0 ? 0 : numerator / denominator;
    }

    // Clasificar la fuerza de la correlacion
    private String correlationStrength(double corr) {
        double absCorr = Math.abs(corr);
        if (absCorr >= 0.8) return "strong";
        else if (absCorr >= 0.5) return "moderate";
        else if (absCorr >= 0.3) return "weak";
        else return "very weak or none";
    }
    @Override
    protected void takeDown() {
    	 try {
    	        DFService.deregister(this);
    	        System.out.println(getLocalName() + " deregistered from the DF.");
    	    } catch (FIPAException fe) {
    	        fe.printStackTrace();
    	    }
        System.out.println(getLocalName() + " exiting. Correlation agent terminated.");
    }
}
