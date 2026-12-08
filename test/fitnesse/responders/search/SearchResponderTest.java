// Copyright (C) 2003-2009 by Object Mentor, Inc. All rights reserved.
// Released under the terms of the CPL Common Public License version 1.0.
package fitnesse.responders.search;

import fitnesse.FitNesseContext;
import fitnesse.http.MockRequest;
import fitnesse.http.MockResponseSender;
import fitnesse.http.Request;
import fitnesse.http.Response;
import fitnesse.testutil.FitNesseUtil;
import fitnesse.wiki.*;
import org.junit.Before;
import org.junit.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Properties;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static util.RegexTestCase.assertDoesntHaveRegexp;
import static util.RegexTestCase.assertHasRegexp;
import static util.RegexTestCase.assertSubString;

public class SearchResponderTest {
  private SearchResponder responder;
  private MockRequest request;
  private FitNesseContext context;

  @Before
  public void setUp() throws Exception {
    context = FitNesseUtil.makeTestContext();
    WikiPage somePage = WikiPageUtil.addPage(context.getRootPage(), PathParser.parse("SomePage"), "has something in it");

    WikiPageUtil.addPage(somePage, PathParser.parse("SomeTest"), "test page content");
    WikiPageUtil.addPage(somePage, PathParser.parse("SomeSuite"), "suite page content");
    request = new MockRequest();
    request.addInput("searchString", "blah");
    request.addInput("searchType", "blah");
    responder = new SearchResponder();
  }

  @Test
  public void testHtmlWithMethodWithAllScope() throws Exception {
    WikiPage somePage = context.getRootPage().getChildPage("SomePage");
    WikiPageUtil.addPage(somePage, PathParser.parse("PageOne"), "has PageOne content");
    WikiPageUtil.addPage(somePage, PathParser.parse("PageOne.PageOneChild"),
      "|Some method|");
    WikiPageUtil.addPage(somePage, PathParser.parse("PageTwo"), "has PageTwo content");
    WikiPageUtil.addPage(somePage, PathParser.parse("PageTwo.PageTwoChild"),
      "|Some method|");

    String content = getResponseContentUsingMethodName("|Some method|", "root");

    assertHasRegexp("SomePage.PageOne.PageOneChild", content);
    assertHasRegexp("SomePage.PageTwo.PageTwoChild", content);
  }

  @Test
  public void testHtmlWithMethodWithDefinedScope() throws Exception {
    WikiPage somePage = context.getRootPage().getChildPage("SomePage");
    WikiPageUtil.addPage(context.getRootPage(), PathParser.parse("Test1"), "|Some method|");
    WikiPage suite11 = WikiPageUtil.addPage(somePage, PathParser.parse("Suite11"), "some content");
    WikiPageUtil.addPage(suite11, PathParser.parse("Suite11Test1"), "|Some method|");

    String content = getResponseContentUsingMethodName("|Some method|", "Suite11");

    assertHasRegexp("SomePage.Suite11.Suite11Test1", content);
    //Exception is thrown if page is not formed properly. Below assert ensures, the page content is valid one.
    assertDoesntHaveRegexp("NullPointerException", content);
    assertDoesntHaveRegexp("SomePage.Test1", content);
  }

  @Test
  public void testHtmlWithMethod() throws Exception {

    WikiPage somePage = context.getRootPage().getChildPage("SomePage").getChildPage("SomeSuite");
    WikiPageUtil.addPage(somePage, PathParser.parse("Test1"), "|Some method|");
    WikiPageUtil.addPage(somePage, PathParser.parse("Test2"), "|Some           method|");
    WikiPageUtil.addPage(somePage, PathParser.parse("Test3"), "|ensure|Some method|");
    WikiPageUtil.addPage(somePage, PathParser.parse("Test4"), "|reject|Some method|");
    WikiPageUtil.addPage(somePage, PathParser.parse("Test5"), "|show|Some method|");
    WikiPageUtil.addPage(somePage, PathParser.parse("Test6"), "|note|Some method|");
    WikiPageUtil.addPage(somePage, PathParser.parse("Test7"), "|check|Some method|checkValue|");
    WikiPageUtil.addPage(somePage, PathParser.parse("Test8"), "|check not|Some method|checkNotValue|");

    WikiPageUtil.addPage(somePage, PathParser.parse("Test11"), "|Some methods|");

    String content = getResponseContentUsingMethodName("|Some method|", "");

    assertHasRegexp("Test1", content);
    assertHasRegexp("Test2", content);
    assertHasRegexp("Test3", content);
    assertHasRegexp("Test4", content);
    assertHasRegexp("Test5", content);
    assertHasRegexp("Test6", content);
    assertHasRegexp("Test7", content);
    assertHasRegexp("Test8", content);
    assertDoesntHaveRegexp("Test11", content);
  }

  @Test
  public void testHtmlWithMethodWithOneParameter() throws Exception {

    WikiPage somePage = context.getRootPage().getChildPage("SomePage").getChildPage("SomeSuite");
    WikiPageUtil.addPage(somePage, PathParser.parse("Test1"), "|Method with|one|param|");
    WikiPageUtil.addPage(somePage, PathParser.parse("Test2"), "|Method     with   |some|   param|");
    WikiPageUtil.addPage(somePage, PathParser.parse("Test3"), "|ensure|Method with|1|param|");
    WikiPageUtil.addPage(somePage, PathParser.parse("Test4"), "|reject|Method with|1|param|");
    WikiPageUtil.addPage(somePage, PathParser.parse("Test5"), "|show|Method with|1|param|");
    WikiPageUtil.addPage(somePage, PathParser.parse("Test6"), "|note|Method with|1|param|");
    WikiPageUtil.addPage(somePage, PathParser.parse("Test7"), "|check|Method with|1|param|checkValue|");
    WikiPageUtil.addPage(somePage, PathParser.parse("Test8"), "|check not|Method with|1|param|checkNotValue|");

    WikiPageUtil.addPage(somePage, PathParser.parse("Test11"), "|Method with params|");

    String content = getResponseContentUsingMethodName("|Method with |1| param|", "root");

    assertHasRegexp("Test1", content);
    assertHasRegexp("Test2", content);
    assertHasRegexp("Test3", content);
    assertHasRegexp("Test4", content);
    assertHasRegexp("Test5", content);
    assertHasRegexp("Test6", content);
    assertHasRegexp("Test7", content);
    assertHasRegexp("Test8", content);
    assertDoesntHaveRegexp("Test11", content);
  }

  @Test
  public void testHtml() throws Exception {
    String content = getResponseContentUsingSearchString("something");

    assertHasRegexp("something", content);
    assertHasRegexp("SomePage", content);
    assertHasRegexp("Found 1 result for your search in \\d+\\.\\d\\d seconds\\.", content);
    assertDoesntHaveRegexp("searchResultsTable\"\\)\\.style\\.display", content);
  }

  @Test
  public void searchWithQueryStringCanBeSavedAsLink() throws Exception {
    request.setQueryString("responder=search&searchType=content&searchString=something");
    String content = getResponseContentUsingSearchString("something");

    assertSubString("To save this search as a link", content);
    assertSubString("?responder=search&searchType=content&searchString=something]]", content);
  }

  @Test
  public void searchWithoutQueryStringCannotBeSavedAsLink() throws Exception {
    String content = getResponseContentUsingSearchString("something");

    assertDoesntHaveRegexp("To save this search as a link", content);
  }

  @Test
  public void testLeadingAndTrailingWhitespaceIsIgnored() throws Exception {
    String content = getResponseContentUsingSearchString("  something  ");

    assertHasRegexp("SomePage", content);
    assertDoesntHaveRegexp("No pages matched your search criteria.", content);
  }

  @Test
  public void testOnlyWhitespaceBringsUpNoResults() throws Exception {
    String content = getResponseContentUsingSearchString("   ");

    assertSubString("No pages matched your search criteria.", content);
  }

  @Test
  public void testTableSorterScript() throws Exception {
    String content = getResponseContentUsingSearchString("something");
    // test only small part, since output is chunked
    assertSubString("tableSorter = new TableSorter('searchResultsTable'", content); //, new DateParser(/^(\\w+) (jan|feb|mar|apr|may|jun|jul|aug|sep|oct|nov|dec) (\\d+) (\\d+).(\\d+).(\\d+) (\\w+) (\\d+)$/,8,2,3,4,5,6));", content);
  }

  @Test
  public void testClientSideSortScript() throws Exception {
    String content = getResponseContentUsingSearchString("something");
    assertHasRegexp("<script src=\"/files/fitnesse/javascript/clientSideSort.js\"> </script>", content);
  }

  @Test
  public void testPageSortLink() throws Exception {
    String content = getResponseContentUsingSearchString("something");
    assertSubString("<a href=\"javascript:void(tableSorter.sort(1));\">Page</a>", content);
  }

  @Test
  public void testLastModifiedSortLink() throws Exception {
    String content = getResponseContentUsingSearchString("something");
    assertSubString("<a href=\"javascript:void(tableSorter.sort(4, 'date'));\">LastModified</a>", content);
  }

  @Test
  public void testNoSearchStringBringsUpNoResults() throws Exception {
    String content = getResponseContentUsingSearchString("");
    assertHasRegexp("No pages matched your search criteria\\. Search took \\d+\\.\\d\\d seconds\\.", content);
    assertSubString("document.getElementById(\"searchResultsTable\").style.display = 'none'", content);
  }

  @Test
  public void testEscapesSearchString() throws Exception {
    String content = getResponseContentUsingSearchString("!+-<&>");
    assertSubString("<title>Content Search Results for '!+-&lt;&amp;&gt;'</title>", content);
  }

  @Test
  public void symbolicLinksAreSearchedByDefault() throws Exception {
    addSymbolicLinkToLinkedPage();
    request.addInput("searchScope", "root");
    String content = getResponseContentUsingSearchString("linked content");

    assertHasRegexp("LinkedPage", content);
    assertHasRegexp("SomePage\\.SymLink", content);
  }

  @Test
  public void symbolicLinksAreSkippedWhenConfigured() throws Exception {
    useContextWithProperty("Search.includeSymLinks", "false");
    addSymbolicLinkToLinkedPage();
    request.addInput("searchScope", "root");
    String content = getResponseContentUsingSearchString("linked content");

    assertHasRegexp("LinkedPage", content);
    assertDoesntHaveRegexp("SomePage\\.SymLink", content);
  }

  @Test
  public void symbolicLinksAreSkippedOnRequest() throws Exception {
    addSymbolicLinkToLinkedPage();
    request.addInput("searchScope", "root");
    request.addInput("includeSymLinks", "false");
    String content = getResponseContentUsingSearchString("linked content");

    assertHasRegexp("LinkedPage", content);
    assertDoesntHaveRegexp("SomePage\\.SymLink", content);
  }

  @Test
  public void symbolicLinksAreSearchedOnRequestAlthoughConfiguredToSkip() throws Exception {
    useContextWithProperty("Search.includeSymLinks", "false");
    addSymbolicLinkToLinkedPage();
    request.addInput("searchScope", "root");
    request.addInput("includeSymLinks", "true");
    String content = getResponseContentUsingSearchString("linked content");

    assertHasRegexp("LinkedPage\">LinkedPage</a>.*?<label></label>\\s*</td>\\s*<td>no</td>", content);
    assertHasRegexp("SomePage\\.SymLink\">SomePage\\.<span class=\"symlink\" title=\"symbolic link\">SymLink</span></a>.*?<label></label>\\s*</td>\\s*<td>yes</td>", content);
    assertSubString("<a href=\"SomePage.SymLink.LinkedChild\">SomePage.<span class=\"symlink\" title=\"symbolic link\">SymLink</span>.LinkedChild</a>", content);
  }

  @Test
  public void allSymbolicLinksInPathAreMarked() throws Exception {
    addSymbolicLinkToLinkedPage();
    request.addInput("searchScope", "root");
    request.addInput("includeSymLinks", "");
    String content = getResponseContentUsingSearchString("linked content");

    assertSubString("<a href=\"LinkedPage.InnerLink\">LinkedPage.<span class=\"symlink\" title=\"symbolic link\">InnerLink</span></a>", content);
    assertSubString("<a href=\"SomePage.SymLink.InnerLink\">SomePage.<span class=\"symlink\" title=\"symbolic link\">SymLink</span>.<span class=\"symlink\" title=\"symbolic link\">InnerLink</span></a>", content);
  }

  @Test
  public void searchStartingAtSymbolicLinkSearchesLinkedPages() throws Exception {
    addSymbolicLinkToLinkedPage();
    request.setResource("SomePage.SymLink");
    request.addInput("includeSymLinks", "false");
    String content = getResponseContentUsingSearchString("linked content");

    assertSubString("<a href=\"SomePage.SymLink.LinkedChild\">", content);
    assertDoesntHaveRegexp("SomePage\\.SymLink\\.InnerLink", content);
  }

  @Test
  public void wildcardPatternMatchesAnyCharactersForAsterisk() {
    assertEquals("\\QSome\\E.*\\QTest\\E", SearchResponder.wildcardPattern("Some*Test").pattern());
    assertEquals(".*", SearchResponder.wildcardPattern("*").pattern());
    assertEquals("\\Qa.b\\E.*", SearchResponder.wildcardPattern("a.b*").pattern());
  }

  @Test
  public void titleSearchWithWildcards() throws Exception {
    request.addInput("searchType", "Search Titles");
    request.addInput("useWildcards", "on");
    String content = getResponseContentUsingSearchString("some*test");

    assertSubString("<a href=\"SomePage.SomeTest\">", content);
    assertDoesntHaveRegexp("<a href=\"SomePage.SomeSuite\">", content);
  }

  @Test
  public void asteriskIsLiteralWithoutWildcards() throws Exception {
    request.addInput("searchType", "Search Titles");
    String content = getResponseContentUsingSearchString("some*test");

    assertSubString("No pages matched your search criteria.", content);
  }

  @Test
  public void asteriskAloneFindsAllPages() throws Exception {
    request.addInput("searchType", "Search Titles");
    request.addInput("searchScope", "root");
    request.addInput("useWildcards", "on");
    String content = getResponseContentUsingSearchString("*");

    assertSubString("<a href=\"SomePage\">", content);
    assertSubString("<a href=\"SomePage.SomeTest\">", content);
    assertSubString("<a href=\"SomePage.SomeSuite\">", content);
  }

  @Test
  public void contentSearchWithWildcards() throws Exception {
    request.addInput("searchType", "Search Content");
    request.addInput("useWildcards", "on");
    request.addInput("searchScope", "root");
    String content = getResponseContentUsingSearchString("TEST*content");

    assertSubString("<a href=\"SomePage.SomeTest\">", content);
    assertDoesntHaveRegexp("<a href=\"SomePage.SomeSuite\">", content);
  }

  @Test
  public void searchShowsNoChangedLines() {
    responder.setRequest(request);
    assertFalse(responder.showsChangedLines());
    assertTrue(responder.getChangedLines(context.getRootPage()).isEmpty());
  }

  @Test
  public void searchThreadsComeFromThePropertyAndDefaultToOne() {
    assertEquals(1, ResultResponder.searchThreads(null));
    assertEquals(3, ResultResponder.searchThreads("3"));
    assertEquals(8, ResultResponder.searchThreads(" 8 "));
    assertEquals(1, ResultResponder.searchThreads("0"));
    assertEquals(1, ResultResponder.searchThreads("many"));
  }

  @Test
  public void searchWithMoreThreadsFindsSamePages() throws Exception {
    addSymbolicLinkToLinkedPage();
    request.addInput("searchScope", "root");
    request.addInput("includeSymLinks", "on");
    String sequential = getResponseContentUsingSearchString("linked content");
    assertEquals(1, responder.getSearchThreads());
    useContextWithProperty("Search.threads", "4");
    addSymbolicLinkToLinkedPage();
    String parallel = getResponseContentUsingSearchString("linked content");

    assertEquals(4, responder.getSearchThreads());
    assertEquals(resultRows(sequential), resultRows(parallel));
    assertTrue(resultRows(parallel).contains("SomePage.SymLink.InnerLink"));
  }

  private List<String> resultRows(String content) {
    List<String> rows = new ArrayList<>();
    Matcher matcher = Pattern.compile("<a href=\"([^\"?]+)\">").matcher(content);
    while (matcher.find()) {
      rows.add(matcher.group(1));
    }
    return rows;
  }

  private void useContextWithProperty(String name, String value) {
    Properties properties = new Properties();
    properties.setProperty(name, value);
    context = FitNesseUtil.makeTestContext(properties);
    WikiPageUtil.addPage(context.getRootPage(), PathParser.parse("SomePage"), "has something in it");
  }

  private void addSymbolicLinkToLinkedPage() {
    WikiPage root = context.getRootPage();
    WikiPage linkedPage = WikiPageUtil.addPage(root, PathParser.parse("LinkedPage"), "linked content");
    WikiPageUtil.addPage(linkedPage, PathParser.parse("LinkedChild"), "linked content");
    WikiPageUtil.addPage(root, PathParser.parse("OtherPage"), "linked content");
    addSymbolicLink(linkedPage, "InnerLink", ".OtherPage");
    addSymbolicLink(root.getChildPage("SomePage"), "SymLink", ".LinkedPage");
  }

  private void addSymbolicLink(WikiPage page, String linkName, String linkPath) {
    PageData data = page.getData();
    data.getProperties().set(SymbolicPage.PROPERTY_NAME).set(linkName, linkPath);
    page.commit(data);
  }

  private String getResponseContentUsingSearchString(String searchString) throws Exception {
    request.addInput("searchString", searchString);
    request.addInput(Request.NOCHUNK, "");
    Response response = responder.makeResponse(context, request);
    MockResponseSender sender = new MockResponseSender();
    sender.doSending(response);
    return sender.sentData();
  }

  private String getResponseContentUsingMethodName(String searchString, String searchScope) throws Exception {
    request.addInput("searchString", searchString);
    request.addInput("isMethodSearch", "true");
    request.addInput("searchScope", searchScope);
    if (!(searchScope.equals("root") || searchScope.isEmpty())) {
      //This is specific to test data defined in testHtmlWithMethodWithDefinedScope when specific option is selected.
      request.setResource("SomePage.Suite11.Suite11Test1");
    }
    request.addInput(Request.NOCHUNK, "");
    Response response = responder.makeResponse(context, request);
    MockResponseSender sender = new MockResponseSender();
    sender.doSending(response);
    return sender.sentData();
  }

  @Test
  public void testTitle() {
    request.addInput("searchType", "something with the word title in it");
    responder.setRequest(request);
    String title = responder.getTitle();
    assertSubString("Title Search Results", title);

    request.addInput("searchType", "something with the word content in it");
    title = responder.getTitle();
    assertSubString("Content Search Results", title);
  }

  @Test
  public void testLinkShouldContainFullPagePath() throws Exception {
    request.setResource("SomePage");
    String searchPageContent = getResponseContentUsingSearchString("test page");

    assertSubString("<a href=\"SomePage.SomeTest?test\">Test</a>", searchPageContent);
  }

  @Test
  public void suiteLinkShouldContainFullPagePath() throws Exception {
    request.setResource("SomePage");
    String searchPageContent = getResponseContentUsingSearchString("suite page");

    assertSubString("<a href=\"SomePage.SomeSuite?suite\">Suite</a>", searchPageContent);
  }
  @Test
  public void tagsShouldBeEscaped() throws Exception {
    WikiPage somePage = context.getRootPage().getChildPage("SomePage");
    PageData data = somePage.getData();
    data.setAttribute(WikiPageProperty.SUITES, " <script>TEST</script> ");
    somePage.commit(data);
    String searchPageContent = getResponseContentUsingSearchString("something");

    assertSubString("&lt;script&gt;TEST&lt;/script&gt;", searchPageContent);
  }
}
