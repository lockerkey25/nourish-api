/**
 * WHAT IS A BACKEND?
 *   A program that waits for requests and sends back answers. Here the
 *   phone app asks "GET /api/health" and we answer with JSON.
 *
 * SPRING vs SPRING BOOT
 *   Spring       = a framework that creates your objects and connects them.
 *   Spring Boot  = Spring plus sensible defaults and a built-in web server
 *                  (Tomcat), so you can just run the app.
 *
 * THE CENTRAL IDEA: "BEANS"
 *   Normally you write  new HealthController()  yourself.
 *   With Spring, Spring creates it for you. An object that Spring creates
 *   and manages is called a BEAN. This is "Inversion of Control".
 *   When one bean needs another, Spring passes it in. That is
 *   "Dependency Injection".
 *
 * HOW SPRING FINDS THIS CLASS
 *   NourishApiApplication has @SpringBootApplication. At startup Spring
 *   scans its package (com.nourish) and sub-packages for annotated classes.
 *   A class outside com.nourish would not be found.
 *
 * THE JOURNEY OF ONE REQUEST
 *   phone -> Tomcat (receives HTTP) -> DispatcherServlet (Spring's router)
 *         -> this method -> returns a Java object
 *         -> Jackson turns it into JSON -> back to the phone
 *
 * LAYERS YOU WILL ADD LATER
 *   Controller  talks HTTP (this file). Keep it thin.
 *   Service     holds the business rules.
 *   Repository  talks to the database.
 *
 * WHAT IS AN ANNOTATION?
 *   A word starting with @. It is a label. It does nothing by itself;
 *   Spring reads the label and acts on it.
 * =====================================================================
 */

// The package is this file's namespace. It matches the folder com/nourish.
package com.nourish;

// "import" lets us use a short name for a class that lives in a library.
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Answers "is the server alive?" requests.
 * (A comment starting with two stars is Javadoc: editors show it on hover.)
 */
@RestController // "Spring, this class handles web requests; return values are data (JSON), not web pages."
public class HealthController { // public = visible everywhere; the class name must match the file name

    /**
     * The shape of our answer.
     * A record is a short class that only holds data. Java writes the
     * constructor and the accessors ok(), mode(), model() for us.
     * boolean = true/false, String = text. Java checks these types
     * before the program runs.
     */
    public record HealthResponse(boolean ok, String mode, String model) {}

    private final NourishProperties props; // final = set once, never changed

    // The constructor says what this class needs. Spring passes it in (dependency injection).
    public HealthController(NourishProperties props) {
        this.props = props;
    }

    @GetMapping("/api/health") // run this method for HTTP GET on this path (GET = "give me something")
    public HealthResponse health() { // "HealthResponse" is the type this method returns
        // "new" creates one object. The order of values matches the record: ok, mode, model.
        // Becomes: {"ok":true,"mode":"mock","model":"gemini-3.8-flash"}
        // The last two come from application.properties, through NourishProperties.
        return new HealthResponse(true, props.effectiveMode(), props.gemini().model());
    }
}
