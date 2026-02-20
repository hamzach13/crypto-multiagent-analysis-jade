Groupo:
- Hamza Mohamed Aziz
- El Blidi Majd
- Tahri Jautei Hassani Mamoun
- El Fakhouri Adam


# Análisis de Datos de Criptomonedas con JADE

Este proyecto implementa un sistema multiagente desarrollado con JADE (Java Agent DEvelopment Framework) para analizar y visualizar datos reales de criptomonedas como Bitcoin (BTC), Ethereum (ETH) y Solana (SOL). Cada agente tiene un rol específico: scraping, análisis estadístico o visualización.

## Agentes del Sistema

### ScraperAgent
- Se encarga de recopilar datos (últimos 30 días) mediante scraping web.
- Extrae precios, volumen de transacciones, fechas, etc.
- Envía los datos a los agentes de análisis correspondientes.

### VolatilityAnalysisAgent
- Calcula la volatilidad diaria de cada criptomoneda.
- Identifica el día más volátil de la semana para cada moneda.
- Devuelve un resumen textual y datos para graficar.

### PerformanceAnalysisAgent
- Calcula el crecimiento porcentual acumulado por criptomoneda.
- Determina cuál tuvo el mejor rendimiento global.
- Envía los datos necesarios para graficar el rendimiento.

### CorrelationAnalysisAgent
- Analiza la relación entre volumen de intercambio y volatilidad de cada moneda.
- Produce datos para gráficos de dispersión por moneda.

### VisualizationAgent
- Proporciona una interfaz gráfica (GUI) al usuario.
- Permite seleccionar preguntas (sobre volatilidad, rendimiento, correlación volumen y volatilidad).
- Se pone en contacto con el agente encargado de tratar la pregunta seleccionada por el usuario.
- Muestra resultados como texto o gráficos (barras y dispersión).

## Cómo ejecutar el proyecto

1. Abrir Eclipse (u otro entorno compatible con JADE).
2. Importar el proyecto Java como un proyecto existente.
3. Asegurarse de tener JADE correctamente configurado en el classpath.
4. Ejecutar JADE con GUI:
   - Usa la configuración de ejecución:  
     Arguments → -gui VisualizationAgent:lesagents.VisualizationAgent;VolatilityAgent:lesagents.VolatilityAnalysisAgent;ScraperAgent:lesagents.ScraperAgent;PerformanceAgent:lesagents.PerformanceAnalysisAgent;EfficiencyAgent:lesagents.EfficiencyAgent;CorrelationAgent:lesagents.CorrelationAnalysisAgent

## Estructura del proyecto

```
lesagents/
├── CryptoData.java
├── ScraperAgent.java
├── VisualizationAgent.java
├── VolatilityAnalysisAgent.java
├── PerformanceAnalysisAgent.java
└── CorrelationAnalysisAgent.java
```

## Los ficheros .jar a añadir 

commons-codec-1.3.jar  
jade.jar  
jcommon-1.0.24.jar  
jfreechart-1.5.3.jar  
selenium-server-4.32.0.jar  
webdrivermanager-5.5.0-fat.jar