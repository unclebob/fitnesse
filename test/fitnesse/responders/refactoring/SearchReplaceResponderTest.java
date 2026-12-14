package fitnesse.responders.refactoring;

import static org.junit.Assert.*;
import static org.hamcrest.Matchers.*;

import fitnesse.Responder;
import fitnesse.responders.ResponderTestCase;
import fitnesse.wiki.*;
import org.junit.Before;
import org.junit.Test;

import fitnesse.http.MockResponseSender;
import fitnesse.http.Request;
import fitnesse.http.Response;
import fitnesse.testutil.FitNesseUtil;

import java.util.Properties;

public class SearchReplaceResponderTest extends ResponderTestCase {
  private WikiPagePath pagePath;
  private WikiPage somePage;

  @Override
  @Before
  public void setUp() throws Exception {
    super.setUp();
    pagePath = PathParser.parse("SomePage");
    somePage = WikiPageUtil.addPage(root, pagePath, "has something in it");
    request.setResource("SomePage");
  }

  @Override
  protected Responder responderInstance() {
    return new SearchReplaceResponder();
  }

  @Test
  public void testSingleReplacementHtml() throws Exception {
    String content = getResponseContentUsingSearchReplaceString("something", "replacedthing");

    assertThat(content, containsString("replacedthing"));
    assertThat(content, containsString("SomePage"));
  }

  @Test
  public void multipleReplacements() throws Exception {
    WikiPageUtil.addPage(somePage, PathParser.parse("ChildPage"), "this page has something too.");
    String content = getResponseContentUsingSearchReplaceString("something", "replacedthing");
    assertThat(content, containsString("SomePage"));
    assertThat(content, containsString("ChildPage"));
  }

  @Test
  public void onlyReplacedPagesAreListed() throws Exception {
    WikiPageUtil.addPage(somePage, PathParser.parse("ChildPage"), "this page has nothing to replace.");
    String content = getResponseContentUsingSearchReplaceString("something", "replacedthing");
    assertThat(content, containsString("SomePage"));
    assertThat(content, not(containsString("ChildPage")));
  }

  @Test
  public void testReplacement() throws Exception {
    getResponseContentUsingSearchReplaceString("something", "replacedthing");
    WikiPage page = root.getPageCrawler().getPage(pagePath);
    assertThat(page.getData().getContent(), containsString("has replacedthing in it"));
  }

  @Test
  public void noPageMatched() throws Exception {
    String content = getResponseContentUsingSearchReplaceString("non-available text", "replaced");

    assertThat(content, containsString("No pages matched your search criteria."));
  }

  @Test
  public void onlySelectedPageAndChildrenAreSearched() throws Exception {
    request.setResource("SomePage.ChildPage");
    WikiPageUtil.addPage(somePage, PathParser.parse("ChildPage"), "this page has something to replace.");
    String content = getResponseContentUsingSearchReplaceString("something", "replacedthing");
    assertThat(content, not(containsString("<a href=\"SomePage\">")));
    assertThat(content, containsString("SomePage.ChildPage"));
  }

  @Test
  public void replacesInPagesBehindSymbolicLinks() throws Exception {
    addSymbolicLinkToLinkedPage();

    String content = getResponseContentUsingSearchReplaceString("something", "replacedthing");

    assertThat(content, containsString("SomePage.SymLink"));
    assertEquals("linked page has replacedthing too", root.getChildPage("LinkedPage").getData().getContent());
  }

  @Test
  public void replacesInWholeWikiForScopeRoot() throws Exception {
    request.setResource("SomePage.ChildPage");
    WikiPageUtil.addPage(somePage, PathParser.parse("ChildPage"), "this page has something to replace.");
    WikiPageUtil.addPage(root, PathParser.parse("OtherPage"), "other page has something too");
    request.addInput("searchScope", "root");

    getResponseContentUsingSearchReplaceString("something", "replacedthing");

    assertEquals("other page has replacedthing too", root.getChildPage("OtherPage").getData().getContent());
    assertEquals("has replacedthing in it", root.getChildPage("SomePage").getData().getContent());
  }

  @Test
  public void replacesInCurrentPageOnlyForScopePageOnly() throws Exception {
    WikiPageUtil.addPage(somePage, PathParser.parse("ChildPage"), "this page has something to replace.");
    request.addInput("searchScope", "pageOnly");

    String content = getResponseContentUsingSearchReplaceString("something", "replacedthing");

    assertThat(content, not(containsString("SomePage.ChildPage")));
    assertEquals("has replacedthing in it", root.getChildPage("SomePage").getData().getContent());
    assertEquals("this page has something to replace.", somePage.getChildPage("ChildPage").getData().getContent());
  }

  @Test
  public void dryRunShowsChangedLinesWithoutSaving() throws Exception {
    request.addInput("dryRun", "Dry run");
    request.addInput(Request.NOCHUNK, "");
    String content = getResponseContentUsingSearchReplaceString("something", "replacedthing");

    assertThat(content, containsString("Dry run (nothing is saved)"));
    assertThat(content, containsString("<th>Changes</th>"));
    assertThat(content, containsString("tableSorter.sort(5, 'date')"));
    assertThat(content, containsString("<td class=\"before\"><pre>has <mark>something</mark> in it</pre></td><td class=\"after\"><pre>has <mark>replacedthing</mark> in it</pre></td>"));
    assertEquals("has something in it", root.getChildPage("SomePage").getData().getContent());
  }

  @Test
  public void changedLinesAreOnlyShownForDryRun() throws Exception {
    String content = getResponseContentUsingSearchReplaceString("something", "replacedthing");

    assertThat(content, not(containsString("class=\"changedLines\"")));
    assertThat(content, not(containsString("<th>Changes</th>")));
    assertThat(content, not(containsString("To save this search as a link")));
    assertEquals("has replacedthing in it", root.getChildPage("SomePage").getData().getContent());
  }

  private void addSymbolicLinkToLinkedPage() {
    WikiPageUtil.addPage(root, PathParser.parse("LinkedPage"), "linked page has something too");
    PageData data = somePage.getData();
    data.getProperties().set(SymbolicPage.PROPERTY_NAME).set("SymLink", ".LinkedPage");
    somePage.commit(data);
  }

  @Test
  public void hasNoChangedLinesBeforeADryRun() {
    SearchReplaceResponder searchReplaceResponder = (SearchReplaceResponder) responder;
    searchReplaceResponder.setRequest(request);
    assertTrue(searchReplaceResponder.getChangedLines(somePage).isEmpty());

    request.addInput("dryRun", "Dry run");
    assertTrue(searchReplaceResponder.getChangedLines(somePage).isEmpty());
  }

  @Test
  public void replacesWithOneThreadOnlyAlthoughConfiguredForMore() throws Exception {
    Properties properties = new Properties();
    properties.setProperty("Search.threads", "4");
    context = FitNesseUtil.makeTestContext(properties);
    root = context.getRootPage();
    somePage = WikiPageUtil.addPage(root, pagePath, "has something in it");

    getResponseContentUsingSearchReplaceString("something", "replacedthing");

    assertEquals(1, ((SearchReplaceResponder) responder).getSearchThreads());
    assertEquals("has replacedthing in it", somePage.getData().getContent());
  }

  @Test
  public void skipsPagesBehindSymbolicLinksWhenConfigured() throws Exception {
    Properties properties = new Properties();
    properties.setProperty("Search.includeSymLinks", "false");
    context = FitNesseUtil.makeTestContext(properties);
    root = context.getRootPage();
    somePage = WikiPageUtil.addPage(root, pagePath, "has something in it");
    addSymbolicLinkToLinkedPage();

    String content = getResponseContentUsingSearchReplaceString("something", "replacedthing");

    assertThat(content, not(containsString("SomePage.SymLink")));
    assertEquals("linked page has something too", root.getChildPage("LinkedPage").getData().getContent());
    assertEquals("has replacedthing in it", somePage.getData().getContent());
  }

  private String getResponseContentUsingSearchReplaceString(String searchString, String replacementString) throws Exception {
    request.addInput("searchString", searchString);
    request.addInput("replacementString", replacementString);
    Response response = responder.makeResponse(context, request);
    MockResponseSender sender = new MockResponseSender();
    sender.doSending(response);
    return sender.sentData();
  }

}
