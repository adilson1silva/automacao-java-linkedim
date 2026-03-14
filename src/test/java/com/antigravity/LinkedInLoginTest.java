package com.antigravity;

import io.github.bonigarcia.wdm.WebDriverManager;
import org.openqa.selenium.By;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.WebElement;
import org.openqa.selenium.chrome.ChromeDriver;
import org.openqa.selenium.support.ui.ExpectedConditions;
import org.openqa.selenium.support.ui.WebDriverWait;
import org.testng.Assert;
import org.testng.annotations.AfterMethod;
import org.testng.annotations.BeforeMethod;
import org.testng.annotations.Test;

import java.io.InputStream;
import java.time.Duration;
import java.util.Properties;

public class LinkedInLoginTest {

    private WebDriver driver;
    private WebDriverWait wait;

    @BeforeMethod
    public void setUp() {
        // Automatically download and setup ChromeDriver
        WebDriverManager.chromedriver().setup();
        
        // Initialize ChromeDriver instance
        driver = new ChromeDriver();
        
        // Maximize window
        driver.manage().window().maximize();
        
        // Setup explicit wait
        wait = new WebDriverWait(driver, Duration.ofSeconds(10));
    }

    @Test
    public void testLinkedInLogin() throws Exception {
        // Load properties from config.properties file
        Properties props = new Properties();
        try (InputStream input = getClass().getClassLoader().getResourceAsStream("config.properties")) {
            if (input == null) {
                Assert.fail("Desculpe, não foi possível encontrar o arquivo config.properties. Verifique se ele está na pasta src/test/resources.");
                return;
            }
            props.load(input);
        } catch (Exception e) {
            Assert.fail("Erro ao carregar o arquivo de propriedades: " + e.getMessage());
        }

        String userEmail = props.getProperty("linkedin.email");
        String userPassword = props.getProperty("linkedin.password");

        // Validate if user has updated the credentials
        if (userEmail == null || userEmail.isEmpty() || userEmail.equals("SEU_EMAIL_AQUI")) {
            Assert.fail("Por favor, configure o linkedin.email no arquivo src/test/resources/config.properties");
        }

        if (userPassword == null || userPassword.isEmpty() || userPassword.equals("SUA_SENHA_AQUI")) {
            Assert.fail("Por favor, configure a linkedin.password no arquivo src/test/resources/config.properties");
        }

        // Load search properties
        Properties searchProps = new Properties();
        try (InputStream input = getClass().getClassLoader().getResourceAsStream("search_config.properties")) {
            if (input == null) {
                System.out.println("Aviso: search_config.properties não encontrado. Usando valores padrão para a busca.");
            } else {
                searchProps.load(input);
            }
        } catch (Exception e) {
            System.err.println("Erro ao carregar search_config.properties: " + e.getMessage());
        }

        String jobTitle = searchProps.getProperty("search.job.title", "Desenvolvedor Java");
        String location = searchProps.getProperty("search.location", "Portugal");
        String datePosted = searchProps.getProperty("search.date.posted", "Última semana");
        boolean easyApply = Boolean.parseBoolean(searchProps.getProperty("search.easy.apply", "true"));

        // Navigate to LinkedIn login page
        driver.get("https://www.linkedin.com/login");

        // Find email field and enter email
        WebElement emailField = wait.until(ExpectedConditions.visibilityOfElementLocated(By.id("username")));
        emailField.clear();
        emailField.sendKeys(userEmail);

        // Find password field and enter password
        WebElement passwordField = driver.findElement(By.id("password"));
        passwordField.clear();
        passwordField.sendKeys(userPassword);

        // Find and click the login button
        WebElement loginButton = driver.findElement(By.xpath("//button[@type='submit' and contains(text(), 'Sign in') or contains(text(), 'Entrar')]"));
        loginButton.click();

        // Verify successful login by checking for a specific element on the dashboard
        // For example, the profile icon or search bar. Here we wait for the global nav to appear.
        try {
            WebElement globalNav = wait.until(ExpectedConditions.visibilityOfElementLocated(By.id("global-nav")));
            Assert.assertTrue(globalNav.isDisplayed(), "Login was not successful, global-nav not found.");
            System.out.println("Login efetuado com sucesso!");
        } catch (Exception e) {
            Assert.fail("Falha no login ou página demorou muito para carregar. Verifique suas credenciais.");
        }

        // ==========================================
        // FLUXO DE BUSCA DE VAGAS
        // ==========================================
        System.out.println("Iniciando a busca de vagas para: " + jobTitle + " em " + location);
        try {
            String searchUrl = "https://www.linkedin.com/jobs/search/?keywords=" 
                    + java.net.URLEncoder.encode(jobTitle, java.nio.charset.StandardCharsets.UTF_8) 
                    + "&location=" + java.net.URLEncoder.encode(location, java.nio.charset.StandardCharsets.UTF_8);
            driver.get(searchUrl);

            // Aguarda o carregamento da lista de resultados
            Thread.sleep(5000); // Usado para evitar TimeoutException se a UI não renderizar a lista no formato exato esperado
            System.out.println("Página de vagas carregada.");

            // 1. Aplicar filtro de Data de Publicação, se não for vazio ou "Qualquer data"
            if (!datePosted.isEmpty() && !datePosted.equalsIgnoreCase("Qualquer data") && !datePosted.equalsIgnoreCase("Any time")) {
                System.out.println("Tentando aplicar filtro de data: " + datePosted);
                try {
                    // Clica no botão do dropdown "Data de anúncio" / "Date posted"
                    WebElement dateDropdown = wait.until(ExpectedConditions.elementToBeClickable(
                            By.xpath("//button[contains(@aria-label, 'Data de anúncio') or contains(@aria-label, 'Date posted') or contains(text(), 'Data de anúncio') or contains(text(), 'Date posted')]")));
                    dateDropdown.click();
                    Thread.sleep(1000);

                    // Seleciona a opção desejada pelo texto ("Última semana", "Past week", etc)
                    WebElement dateOption = wait.until(ExpectedConditions.elementToBeClickable(
                            By.xpath("//label[.//span[text()='" + datePosted + "'] or contains(., '" + datePosted + "')]")));
                    dateOption.click();
                    Thread.sleep(1000);

                    // Clica em "Exibir resultados" / "Show results" do dropdown
                    WebElement applyDateBtn = wait.until(ExpectedConditions.elementToBeClickable(
                            By.xpath("//div[contains(@class, 'reusable-search-filter-dropdown')]//button[contains(@class, 'artdeco-button--primary') and (contains(., 'Exibir resultados') or contains(., 'Show results') or contains(., 'Aplicar') or contains(., 'Apply'))]")));
                    applyDateBtn.click();
                    Thread.sleep(3000); // Aguarda a página recarregar com o filtro
                    System.out.println("Filtro de data aplicado com sucesso.");
                } catch (Exception e) {
                    System.err.println("Não foi possível aplicar o filtro de data. Pode haver variação de idioma na interface. Erro: " + e.getMessage());
                }
            }

            // 2. Aplicar filtro de Candidatura Simplificada (Easy Apply)
            if (easyApply) {
                System.out.println("Tentando aplicar filtro de Candidatura Simplificada...");
                try {
                    // O filtro Easy Apply muitas vezes é um toggle form na barra superior
                    WebElement easyApplyToggle = wait.until(ExpectedConditions.elementToBeClickable(
                            By.xpath("//button[contains(@aria-label, 'Candidatura simplificada') or contains(@aria-label, 'Easy Apply') or contains(text(), 'Candidatura simplificada') or contains(text(), 'Easy Apply')]")));
                    
                    // Verifica se já está pressionado para não desativar sem querer
                    String isPressed = easyApplyToggle.getAttribute("aria-pressed");
                    if (isPressed == null || !isPressed.equals("true")) {
                         easyApplyToggle.click();
                         Thread.sleep(3000); // Aguarda recarregar
                         System.out.println("Filtro de Candidatura Simplificada aplicado com sucesso.");
                    } else {
                         System.out.println("Filtro de Candidatura Simplificada já estava ativado.");
                    }
                } catch (Exception e) {
                    System.err.println("Não foi possível aplicar filtro de candidatura simplificada. Erro: " + e.getMessage());
                }
            }

            System.out.println("Busca de vagas concluída com filtros: " + jobTitle + ", " + location + ", Data: " + datePosted + ", Easy Apply: " + easyApply);
            
        } catch (Exception e) {
            Assert.fail("Ocorreu um erro durante a busca de vagas: " + e.getMessage());
        }
    }

    @AfterMethod
    public void tearDown() {
        // Close the browser after the test
        if (driver != null) {
            // Uncomment the line below to automatically close the browser after test completion
            // driver.quit();
            System.out.println("Navegador mantido aberto para visualização. Descomente driver.quit() para fechar automaticamente.");
        }
    }
}
