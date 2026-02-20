package lesagents;

import jade.core.AID;
import jade.core.Agent;
import jade.core.behaviours.CyclicBehaviour;
import jade.domain.DFService;
import jade.domain.FIPAException;
import jade.domain.FIPAAgentManagement.DFAgentDescription;
import jade.domain.FIPAAgentManagement.ServiceDescription;
import jade.lang.acl.ACLMessage;
import jade.lang.acl.MessageTemplate;
import jade.lang.acl.UnreadableException;

import javax.swing.*;

import org.jfree.chart.ChartFactory;
import org.jfree.chart.ChartPanel;
import org.jfree.chart.JFreeChart;
import org.jfree.chart.plot.CategoryPlot;
import org.jfree.chart.plot.PlotOrientation;
import org.jfree.data.category.DefaultCategoryDataset;
import org.jfree.data.xy.XYSeries;
import org.jfree.data.xy.XYSeriesCollection;

import java.awt.*;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.util.*;
import java.util.List;

public class VisualizationAgent extends Agent {

    private JFrame frame;
    private JComboBox<String> questionBox;
    private JTextArea outputArea;
    private JPanel chartContainer;

    // Devuelve el tipo de servicio correspondiente a cada pregunta
    private String getAgentNameForQuestion(String question) {
        switch (question) {
            case "Is there a correlation between trading volume and volatility for each asset?":
                return "correlation";
            case "Which coin had the best overall performance?":
                return "performance";
            case "Which day of the week is the most volatile for each coin?":
                return "volatility";
            default:
                return "";
        }
    }

    // Muestra un grafico de barras de la volatilidad semanal por moneda
    private void displayVolatilityChart(Map<String, Map<String, Double>> allVols) {
        DefaultCategoryDataset dataset = new DefaultCategoryDataset();
        List<String> weekdays = Arrays.asList("Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday", "Sunday");

        Map<String, Double> globalSum = new HashMap<>();
        Map<String, Integer> globalCount = new HashMap<>();

        for (String coin : allVols.keySet()) {
            Map<String, Double> map = allVols.get(coin);
            for (String wd : weekdays) {
                double val = map.getOrDefault(wd, 0.0);
                dataset.addValue(val, coin, wd);

                globalSum.put(wd, globalSum.getOrDefault(wd, 0.0) + val);
                globalCount.put(wd, globalCount.getOrDefault(wd, 0) + 1);
            }
        }

        for (String wd : weekdays) {
            double avg = globalSum.get(wd) / globalCount.get(wd);
            dataset.addValue(avg, "Global Avg", wd);
        }

        JFreeChart chart = ChartFactory.createBarChart(
                "Average Volatility per Weekday (by Coin and Global)",
                "Weekday", "Average Volatility", dataset);

        ChartPanel chartPanel = new ChartPanel(chart);
        chartPanel.setPreferredSize(new Dimension(580, 280));

        chartContainer.removeAll();
        chartContainer.add(chartPanel, BorderLayout.CENTER);
        chartContainer.revalidate();
        chartContainer.repaint();
    }

    // Muestra graficos de dispersion entre volumen y volatilidad para cada moneda
    private void displayScatterCharts(Map<String, List<double[]>> dataMap) {
        JPanel scatterPanel = new JPanel(new GridLayout(1, dataMap.size(), 10, 10));

        for (Map.Entry<String, List<double[]>> entry : dataMap.entrySet()) {
            String coin = entry.getKey();
            List<double[]> points = entry.getValue();

            XYSeries series = new XYSeries(coin);
            for (double[] point : points) {
                series.add(point[0], point[1]);
            }

            XYSeriesCollection dataset = new XYSeriesCollection(series);
            JFreeChart chart = ChartFactory.createScatterPlot(
                    coin.toUpperCase() + ": Volume vs Volatility",
                    "Volume", "Volatility",
                    dataset,
                    PlotOrientation.VERTICAL,
                    false, true, false
            );

            ChartPanel panel = new ChartPanel(chart);
            panel.setPreferredSize(new Dimension(300, 300));
            scatterPanel.add(panel);
        }

        chartContainer.removeAll();
        chartContainer.add(scatterPanel, BorderLayout.CENTER);
        chartContainer.revalidate();
        chartContainer.repaint();
    }

    // Muestra un grafico de barras del rendimiento de cada moneda
    private void displayPerformanceChart(Map<String, Double> performances) {
        DefaultCategoryDataset dataset = new DefaultCategoryDataset();

        for (Map.Entry<String, Double> entry : performances.entrySet()) {
            String coin = entry.getKey();
            double performance = entry.getValue();
            dataset.addValue(performance * 100, "Performance", coin);
        }

        JFreeChart chart = ChartFactory.createBarChart(
            "Final Cumulative Growth of Cryptocurrencies",
            "Cryptocurrency", "Growth (%)",
            dataset,
            PlotOrientation.VERTICAL,
            false, true, false
        );

        CategoryPlot plot = chart.getCategoryPlot();
        plot.setBackgroundPaint(Color.LIGHT_GRAY);
        plot.setRangeGridlinePaint(Color.WHITE);

        ChartPanel chartPanel = new ChartPanel(chart);
        chartPanel.setPreferredSize(new Dimension(580, 300));

        chartContainer.removeAll();
        chartContainer.add(chartPanel, BorderLayout.CENTER);
        chartContainer.revalidate();
        chartContainer.repaint();
    }

    @Override
    protected void setup() {
        System.out.println(getLocalName() + " is ready to interact with the user.");
        
        // Registro del agente en el DF
        try {
            DFAgentDescription dfd = new DFAgentDescription();
            dfd.setName(getAID());

            ServiceDescription sd = new ServiceDescription();
            sd.setType("visualization");
            sd.setName("visualization");

            dfd.addServices(sd);
            DFService.register(this, dfd);
        } catch (FIPAException e) {
            e.printStackTrace();
        }
        
        setupGUI();

        // Comportamiento ciclico para recibir respuestas de los agentes de analisis
        addBehaviour(new CyclicBehaviour() {
            @Override
            public void action() {
                MessageTemplate template = MessageTemplate.or(
                    MessageTemplate.or(
                        MessageTemplate.or(
                            MessageTemplate.MatchOntology("visualization-data"),
                            MessageTemplate.MatchOntology("performance-chart-data")
                        ),
                        MessageTemplate.MatchOntology("volatility-chart-data")
                    ),
                    MessageTemplate.MatchOntology("correlation-chart-data")
                );

                ACLMessage msg = receive(MessageTemplate.and(template,
                        MessageTemplate.MatchPerformative(ACLMessage.INFORM)));

                if (msg != null) {
                    String ontology = msg.getOntology();
                    try {
                        switch (ontology) {
                            case "visualization-data":
                                String answer = (String) msg.getContentObject();
                                SwingUtilities.invokeLater(() -> outputArea.append(answer + "\n\n"));
                                break;

                            case "volatility-chart-data":
                                Object content = msg.getContentObject();
                                if (content instanceof Map) {
                                    Map<String, Map<String, Double>> allVols = (Map<String, Map<String, Double>>) content;
                                    SwingUtilities.invokeLater(() -> displayVolatilityChart(allVols));
                                    System.out.println("Received chart data and displayed volatility bar chart.");
                                }
                                break;

                            case "correlation-chart-data":
                                Object chartContent = msg.getContentObject();
                                if (chartContent instanceof Map) {
                                    Map<String, List<double[]>> scatterData = (Map<String, List<double[]>>) chartContent;
                                    SwingUtilities.invokeLater(() -> displayScatterCharts(scatterData));
                                    System.out.println("Received chart data and displayed correlation charts.");
                                }
                                break;

                            case "performance-chart-data":
                                Object perfContent = msg.getContentObject();
                                if (perfContent instanceof Map) {
                                    Map<String, Double> perfData = (Map<String, Double>) perfContent;
                                    SwingUtilities.invokeLater(() -> displayPerformanceChart(perfData));
                                    System.out.println("Received performance chart data and displayed it.");
                                }
                                break;

                            default:
                                System.out.println("Unknown ontology: " + ontology);
                                break;
                        }
                    } catch (UnreadableException | ClassCastException e) {
                        e.printStackTrace();
                    }
                } else {
                    block();
                }
            }
        });
    }

    // Configuracion de la interfaz grafica del agente
    private void setupGUI() {
        frame = new JFrame("Crypto Data Analysis");
        frame.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        frame.setExtendedState(JFrame.MAXIMIZED_BOTH);

        JPanel panel = new JPanel();
        panel.setLayout(new BorderLayout());

        String[] questions = {
            "Is there a correlation between trading volume and volatility for each asset?",
            "Which coin had the best overall performance?",
            "Which day of the week is the most volatile for each coin?"
        };

        questionBox = new JComboBox<>(questions);
        JButton askButton = new JButton("Ask");

        // Accion al presionar el boton Ask
        askButton.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                String selectedQuestion = (String) questionBox.getSelectedItem();
                String agentName = getAgentNameForQuestion(selectedQuestion);
                try {
                    DFAgentDescription template = new DFAgentDescription();
                    ServiceDescription sd = new ServiceDescription();
                    sd.setType("analysis");
                    sd.setName(agentName);
                    template.addServices(sd);

                    DFAgentDescription[] result = DFService.search(VisualizationAgent.this, template);
                    if (result.length > 0) {
                        AID receiver = result[0].getName();
                        ACLMessage msg = new ACLMessage(ACLMessage.REQUEST);
                        msg.setOntology("question-request");
                        msg.addReceiver(receiver);
                        send(msg);
                        outputArea.append("Scraping real data...\n");
                        outputArea.append("Sent question to: " + receiver.getLocalName() + "\n\n");
                    } else {
                        outputArea.append("No agent found for: " + selectedQuestion + "\n");
                    }
                } catch (Exception ex) {
                    ex.printStackTrace();
                    outputArea.append("Error sending request for: " + selectedQuestion + "\n");
                }
            }
        });

        JPanel topPanel = new JPanel();
        JLabel introLabel = new JLabel("<html><b>Hello user</b>, please choose a question about cryptocurrencies (BTC, ETH, SOL).<br>The data covers the last 30 days.</html>");
        topPanel.add(introLabel); 
        topPanel.add(questionBox);
        topPanel.add(askButton);

        outputArea = new JTextArea();
        outputArea.setEditable(false);
        JScrollPane scrollPane = new JScrollPane(outputArea);

        panel.add(topPanel, BorderLayout.NORTH);
        panel.add(scrollPane, BorderLayout.CENTER);

        chartContainer = new JPanel(new BorderLayout());
        chartContainer.setPreferredSize(new Dimension(500, 300));
        panel.add(chartContainer, BorderLayout.SOUTH);

        frame.add(panel);
        frame.setVisible(true);
    }
}
