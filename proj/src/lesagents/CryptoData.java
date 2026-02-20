package lesagents;
import java.io.Serializable;
import java.util.Date;

//Clase que representa los datos de una criptomoneda
public class CryptoData implements Serializable {
	
	// Atributos principales
	 private Date date;              // Fecha de los datos
	 public String coin;             // Nombre de la criptomoneda
	 private double marketCap;       // Capitalizacion del mercado
	 private double volume;          // Volumen de transacciones
	 private double close;           // Precio de cierre

    
	 private double open;            // Precio de apertura
	 private double dailyReturn;     // Rentabilidad diaria
	 private double volatility;      // Volatilidad (valor absoluto de la rentabilidad)
	 private String weekday;         // Dia de la semana en texto (e.g. monday)

    public CryptoData(Date date, String coin, double marketCap, double volume, double open, double close) {
        this.date = date;
        this.coin = coin;
        this.marketCap = marketCap;
        this.volume = volume;
        this.close = close;
        this.open = open;

        // Calcula la rentabilidad diaria como (cierre - apertura) / apertura
        this.dailyReturn = (close - open) / open;
        
        // Calcula la volatilidad como valor absoluto de la rentabilidad
        this.volatility = Math.abs(this.dailyReturn);

        // Extrae el dia de la semana a partir de la fecha, en ingles
        this.weekday = new java.text.SimpleDateFormat("EEEE", java.util.Locale.ENGLISH).format(date);
    }

    // Metodos getters (obtener valores)
    public double getDailyReturn() { return dailyReturn; }
    public double getVolatility() { return volatility; }
    public String getWeekday() { return weekday; }
    public double getOpen() {return open;}
	public double getClose() {return close;}
	public Double getVolume() {	return volume;}
	
	// Redefinicion del metodo toString()
    @Override
    public String toString() {
        return coin + " | " + date + " | Open: " + getOpen() + " | Close: " + getClose() + " | Volume: " + volume + " | Return: " + dailyReturn + " | Volatility: " + volatility + " | " + weekday;
    }



	
}
