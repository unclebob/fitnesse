package fitnesse.responders.refactoring;

import fitnesse.FitNesseContext;
import fitnesse.Responder;
import fitnesse.http.MockRequest;
import fitnesse.testutil.FitNesseUtil;
import fitnesse.wiki.PageData;
import fitnesse.wiki.PathParser;
import fitnesse.wiki.SymbolicPage;
import fitnesse.wiki.WikiPage;
import fitnesse.wiki.WikiPageUtil;
import org.junit.Before;
import org.junit.Test;

import java.util.Properties;

import static org.junit.Assert.assertEquals;

/**
 * Renaming and moving a page with refactorReferences, when references are reached via symbolic links.
 */
public class RefactorReferencesSymbolicLinksTest {
  private FitNesseContext context;
  private WikiPage target;
  private WikiPage other;

  @Before
  public void setUp() {
    makeContext(new Properties());
  }

  /**
   * Deep.Target refers to its sibling Deep.PageOne. Reached via the link SymLink on the root, the same reference
   * means .PageOne. OtherPage refers to .PageOne directly.
   */
  private void makeContext(Properties properties) {
    context = FitNesseUtil.makeTestContext(properties);
    WikiPage root = context.getRootPage();
    WikiPageUtil.addPage(root, PathParser.parse("PageOne"), "top");
    WikiPageUtil.addPage(root, PathParser.parse("Deep.PageOne"), "deep");
    WikiPageUtil.addPage(root, PathParser.parse("NewParent"), "");
    target = WikiPageUtil.addPage(root, PathParser.parse("Deep.Target"), "see PageOne");
    other = WikiPageUtil.addPage(root, PathParser.parse("OtherPage"), "see .PageOne");
    PageData data = root.getData();
    data.getProperties().set(SymbolicPage.PROPERTY_NAME).set("SymLink", ".Deep.Target");
    root.commit(data);
  }

  @Test
  public void renameFollowsSymbolicLinksByDefault() throws Exception {
    rename(new MockRequest());

    assertEquals("see NewName", target.getData().getContent());
    assertEquals("see .NewName", other.getData().getContent());
  }

  @Test
  public void renameSkipsSymbolicLinksWhenConfigured() throws Exception {
    makeContext(propertiesWith("Refactor.includeSymLinks", "false"));
    rename(new MockRequest());

    assertEquals("see PageOne", target.getData().getContent());
    assertEquals("see .NewName", other.getData().getContent());
  }

  @Test
  public void renameSkipsSymbolicLinksOnRequest() throws Exception {
    MockRequest request = new MockRequest();
    request.addInput("includeSymLinks", "false");
    rename(request);

    assertEquals("see PageOne", target.getData().getContent());
    assertEquals("see .NewName", other.getData().getContent());
  }

  @Test
  public void renameFollowsSymbolicLinksOnRequestAlthoughConfiguredToSkip() throws Exception {
    makeContext(propertiesWith("Refactor.includeSymLinks", "false"));
    MockRequest request = new MockRequest();
    request.addInput("includeSymLinks", "true");
    rename(request);

    assertEquals("see NewName", target.getData().getContent());
  }

  @Test
  public void searchPropertyDoesNotSkipSymbolicLinks() throws Exception {
    makeContext(propertiesWith("Search.includeSymLinks", "false"));
    rename(new MockRequest());

    assertEquals("see NewName", target.getData().getContent());
  }

  @Test
  public void moveFollowsSymbolicLinksByDefault() throws Exception {
    move(new MockRequest());

    assertEquals("see .NewParent.PageOne", target.getData().getContent());
    assertEquals("see .NewParent.PageOne", other.getData().getContent());
  }

  @Test
  public void moveSkipsSymbolicLinksWhenConfigured() throws Exception {
    makeContext(propertiesWith("Refactor.includeSymLinks", "false"));
    move(new MockRequest());

    assertEquals("see PageOne", target.getData().getContent());
    assertEquals("see .NewParent.PageOne", other.getData().getContent());
  }

  private void rename(MockRequest request) throws Exception {
    request.addInput("newName", "NewName");
    refactor(new RenamePageResponder(), request);
  }

  private void move(MockRequest request) throws Exception {
    request.addInput("newLocation", "NewParent");
    refactor(new MovePageResponder(), request);
  }

  private void refactor(Responder responder, MockRequest request) throws Exception {
    request.setResource("PageOne");
    request.addInput("refactorReferences", "on");
    assertEquals(303, responder.makeResponse(context, request).getStatus());
  }

  private static Properties propertiesWith(String name, String value) {
    Properties properties = new Properties();
    properties.setProperty(name, value);
    return properties;
  }
}
