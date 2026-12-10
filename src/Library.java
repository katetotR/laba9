import org.w3c.dom.*;
import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.transform.*;
import javax.xml.transform.dom.DOMSource;
import javax.xml.transform.stream.StreamResult;
import javax.xml.validation.SchemaFactory;
import javax.xml.xpath.XPathFactory;
import javax.xml.XMLConstants;
import java.io.File;
import java.nio.file.*;
import java.util.ArrayList;

public class Library {
    static final String[] columns = {"ID", "Название", "Автор", "Год", "Цена", "Категория", "Всего", "В наличии"};
    static final String[] fields = {"Название", "Автор", "Год", "Цена", "Категория", "Всего"};
    static final String[] filters = {"Автор", "Год", "Категория"};
    private final Document doc;

    Library() throws Exception {
        doc = read("library.xml");

        var factory = SchemaFactory.newInstance(XMLConstants.W3C_XML_SCHEMA_NS_URI);
        var schema = factory.newSchema(new File("library.xsd"));
        schema.newValidator().validate(new DOMSource(doc));

        for (Element book : books()) {
            if (number(book, "available") > number(book, "total")) {
                throw new IllegalArgumentException("В наличии больше книг, чем всего. ID " + book.getAttribute("id"));
            }
        }
    }

    static Document read(String file) throws Exception {
        var factory = DocumentBuilderFactory.newInstance();
        factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
        return factory.newDocumentBuilder().parse(new File(file));
    }

    static void save(Document document, String file) throws Exception {
        var xpath = XPathFactory.newInstance().newXPath();
        var spaces = xpath.evaluateExpression("//text()[normalize-space(.)='']", document, javax.xml.xpath.XPathNodes.class);
        for (Node space : spaces) {
            space.getParentNode().removeChild(space);
        }
        var writer = TransformerFactory.newInstance().newTransformer();
        writer.setOutputProperty(OutputKeys.INDENT, "yes");
        File temp = new File(file + ".tmp");
        writer.transform(new DOMSource(document), new StreamResult(temp));
        Files.move(temp.toPath(), Path.of(file), StandardCopyOption.REPLACE_EXISTING);
    }

    private ArrayList<Element> books() throws Exception {
        var xpath = XPathFactory.newInstance().newXPath();
        var nodes = xpath.evaluateExpression("/library/book", doc, javax.xml.xpath.XPathNodes.class);
        ArrayList<Element> result = new ArrayList<>();
        for (Node node : nodes) {
            result.add((Element) node);
        }
        return result;
    }

    private static int number(Element book, String name) {
        return Integer.parseInt(book.getAttribute(name));
    }

    private static String text(Element book, String tag) {
        return book.getElementsByTagName(tag).item(0).getTextContent();
    }

    ArrayList<String[]> search(String filter, String query) throws Exception {
        ArrayList<String[]> result = new ArrayList<>();
        query = query.trim().toLowerCase();
        for (Element book : books()) {
            String author = text(book, "author");
            String year = text(book, "year");
            String category = text(book, "category");
            boolean matches = switch (filter) {
                case "Автор" -> author.toLowerCase().contains(query);
                case "Год" -> year.equals(query);
                case "Категория" -> category.toLowerCase().contains(query);
                default -> true;
            };
            if (query.isEmpty() || matches) {
                result.add(new String[]{book.getAttribute("id"), text(book, "title"), author,
                        year, text(book, "price"), category, book.getAttribute("total"), book.getAttribute("available")});
            }
        }
        return result;
    }

    private static String checkPrice(String price) {
        price = price.trim().replace(',', '.');
        if (!price.matches("[0-9]+([.][0-9]{1,2})?")) {
            throw new IllegalArgumentException("Введите цену, например 12,50");
        }
        return price;
    }

    void add(String[] values) throws Exception {
        for (int i = 0; i < values.length; i++) {
            values[i] = values[i].trim();
            if (values[i].isEmpty()) throw new IllegalArgumentException("Заполните поле «" + fields[i] + "»");
        }
        if (!values[2].matches("[1-9][0-9]{3}")) throw new IllegalArgumentException("Год должен состоять из четырёх цифр");
        values[3] = checkPrice(values[3]);
        if (!values[5].matches("[1-9][0-9]{0,8}")) throw new IllegalArgumentException("Количество должно быть целым и положительным");

        int id = 1;
        for (Element old : books()) {
            id = Math.max(id, number(old, "id") + 1);
        }
        Element book = doc.createElement("book");
        book.setAttribute("id", String.valueOf(id));
        book.setAttribute("total", values[5]);
        book.setAttribute("available", values[5]);

        String[] tags = {"title", "author", "year", "price", "category"};
        for (int i = 0; i < tags.length; i++) {
            Element child = doc.createElement(tags[i]);
            child.setTextContent(values[i]);
            book.appendChild(child);
        }
        doc.getDocumentElement().appendChild(book);
        save(doc, "library.xml");
    }

    private Element find(String id) throws Exception {
        for (Element book : books()) {
            if (book.getAttribute("id").equals(id)) return book;
        }
        throw new IllegalArgumentException("Книга не найдена");
    }

    void changePrice(String id, String price) throws Exception {
        find(id).getElementsByTagName("price").item(0).setTextContent(checkPrice(price));
        save(doc, "library.xml");
    }

    String issue(String id) throws Exception {
        Element book = find(id);
        int count = number(book, "available");
        if (count == 0) throw new IllegalArgumentException("Все экземпляры уже выданы");
        book.setAttribute("available", String.valueOf(count - 1));
        save(doc, "library.xml");
        return text(book, "title");
    }
}
