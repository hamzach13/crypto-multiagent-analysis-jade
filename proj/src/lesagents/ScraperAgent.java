package lesagents;

import jade.core.Agent;
import jade.core.behaviours.CyclicBehaviour;
import jade.core.behaviours.OneShotBehaviour;
import jade.domain.DFService;
import jade.domain.FIPAException;
import jade.domain.FIPAAgentManagement.DFAgentDescription;
import jade.domain.FIPAAgentManagement.ServiceDescription;
import jade.lang.acl.ACLMessage;
import jade.lang.acl.MessageTemplate;

import org.openqa.selenium.*;
import org.openqa.selenium.chrome.ChromeDriver;
import io.github.bonigarcia.wdm.WebDriverManager;
import jade.core.AID;

import java.io.Serializable;
import java.text.SimpleDateFormat;
import java.util.*;
import org.openqa.selenium.support.ui.WebDriverWait;
import org.openqa.selenium.support.ui.ExpectedConditions;
import java.time.Duration;

public class ScraperAgent extends Agent {

    @Override
    protected void setup() {
        System.out.println(getLocalName() + " ready to receive scraping requests...");

        // Registrar servicio en el DF
        try {
            DFAgentDescription dfd = new DFAgentDescription();
            dfd.setName(getAID());
            ServiceDescription sd = new ServiceDescription();
            sd.setType("crypto-data");
            sd.setName("crypto-data-scraper");
            dfd.addServices(sd);
            DFService.register(this, dfd);
        } catch (FIPAException e) {
            e.printStackTrace();
        }

        // Comportamiento para recibir mensajes de scraping
        addBehaviour(new CyclicBehaviour() {
            public void action() {
            	MessageTemplate mt = MessageTemplate.and(
                        MessageTemplate.MatchOntology("crypto-data"),
                        MessageTemplate.MatchPerformative(ACLMessage.REQUEST)
                    );
                ACLMessage msg = receive(mt);
                if (msg != null) {
                    String coinId = msg.getContent();  
                    System.out.println(getLocalName() + " received request to scrape: " + coinId);
                    addBehaviour(new ScrapeCoinBehaviour(coinId, msg.getSender())); // responder al agente solicitante
                } else {
                    block();
                }
            }
        });
    }

    // Comportamiento para scrapear una moneda especifica
    private class ScrapeCoinBehaviour extends OneShotBehaviour {
        private final String coinId;
        private final AID requester;

        public ScrapeCoinBehaviour(String coinId, AID requester) {
            this.coinId = coinId;
            this.requester = requester;
        }

        @Override
        public void action() {
            WebDriverManager.chromedriver().setup();
            WebDriver driver = new ChromeDriver();

            try {
                String url = "https://www.coingecko.com/en/coins/" + coinId + "/historical_data";
                driver.get(url);
                Thread.sleep(5000);

                // Aceptar cookies si aparecen
                try {
                    ((JavascriptExecutor) driver).executeScript("window.scrollBy(0, 250);");
                    Thread.sleep(500);
                    WebDriverWait wait = new WebDriverWait(driver, Duration.ofSeconds(5));
                    WebElement cookie = wait.until(ExpectedConditions.elementToBeClickable(By.id("onetrust-accept-btn-handler")));
                    cookie.click();
                    System.out.println(" Accepted cookies");
                    Thread.sleep(1000);
                } catch (Exception e) {
                    System.out.println("No clickable cookie button: " + e.getMessage());
                }

                // Hacer clic en "Show More" hasta dos veces
                for (int i = 0; i < 2; i++) {
                    try {
                        WebElement btn = driver.findElement(By.xpath("//button[.//div[contains(text(), 'Show More')]]"));
                        ((JavascriptExecutor) driver).executeScript("arguments[0].scrollIntoView(true);", btn);
                        btn.click();
                        Thread.sleep(2000);
                    } catch (Exception e) {
                        break;
                    }
                }

                List<WebElement> rows = new ArrayList<>(driver.findElements(By.cssSelector("table tbody tr")));
                Collections.reverse(rows); // invertir el orden para obtener de mas antiguo a reciente
                List<CryptoData> dataList = new ArrayList<>();

                SimpleDateFormat format = new SimpleDateFormat("yyyy-MM-dd");

                double open = 2; // valor inicial ficticio
                for (int i = 0; i < rows.size()-1; i++) {
                    WebElement row = rows.get(i);

                    try {
                        List<WebElement> cols = row.findElements(By.tagName("td"));
                        if (cols.size() == 4) {
                            Date date = format.parse(cols.get(0).getText());
                            double marketcap = parseMoney(cols.get(1).getText());
                            double volume = parseMoney(cols.get(2).getText());
                            double close = parseMoney(cols.get(3).getText());
                            CryptoData data = new CryptoData(date, coinId.toUpperCase(), marketcap, volume, open, close);

                            if (i != 0) {
                                dataList.add(data);
                                System.out.println(data.toString());
                            }
                            open = close; // actualizar apertura para el siguiente dia
                        }
                    } catch (Exception e) {
                        System.out.println("Skip row: " + e.getMessage());
                    }
                }

                // Enviar los datos al agente solicitante
                ACLMessage reply = new ACLMessage(ACLMessage.INFORM);
                reply.setOntology("crypto-data");
                reply.setContent("Real scraped data for " + coinId);
                reply.setContentObject((Serializable) dataList);
                reply.addReceiver(requester);
                myAgent.send(reply);

                System.out.println(getLocalName() + ": sent data for " + coinId + " to " + requester.getLocalName());

            } catch (Exception e) {
                e.printStackTrace();
            } finally {
                driver.quit(); // cerrar navegador
            }
        }

        // Funcion auxiliar para convertir string monetario a double
        private double parseMoney(String value) {
            try {
                return Double.parseDouble(value.replace("$", "").replace(",", "").trim());
            } catch (Exception e) {
                return 0.0;
            }
        }
    }
}
