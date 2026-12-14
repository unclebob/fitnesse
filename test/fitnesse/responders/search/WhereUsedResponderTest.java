// Copyright (C) 2003-2009 by Object Mentor, Inc. All rights reserved.
// Released under the terms of the CPL Common Public License version 1.0.
package fitnesse.responders.search;

import static org.junit.Assert.assertEquals;
import static util.RegexTestCase.assertDoesntHaveRegexp;
import static util.RegexTestCase.assertHasRegexp;
import static util.RegexTestCase.assertSubString;

import fitnesse.FitNesseContext;
import fitnesse.http.MockRequest;
import fitnesse.http.MockResponseSender;
import fitnesse.http.Request;
import fitnesse.http.Response;
import fitnesse.testutil.FitNesseUtil;
import fitnesse.wiki.PageData;
import fitnesse.wiki.PathParser;
import fitnesse.wiki.SymbolicPage;
import fitnesse.wiki.WikiPage;
import fitnesse.wiki.WikiPageUtil;
import org.junit.Before;
import org.junit.Test;

import java.util.Properties;

public class WhereUsedResponderTest {
  private FitNesseContext context;

  @Before
  public void setUp() throws Exception {
    makeContext(new Properties());
  }

  private void makeContext(Properties properties) {
    context = FitNesseUtil.makeTestContext(properties);
    WikiPage root = context.getRootPage();
    WikiPageUtil.addPage(root, PathParser.parse("PageOne"), "PageOne");
    WikiPage pageTwo = WikiPageUtil.addPage(root, PathParser.parse("PageTwo"), "PageOne");
    WikiPageUtil.addPage(pageTwo, PathParser.parse("ChildPage"), ".PageOne");
  }

  @Test
  public void testResponse() throws Exception {
    String content = whereUsedOfPageOne(new MockRequest());

    assertHasRegexp("Where Used", content);
    assertHasRegexp("PageOne", content);
    assertHasRegexp("PageTwo", content);
    assertHasRegexp("PageTwo\\.ChildPage", content);
  }

  @Test
  public void symbolicLinksAreFollowedByDefault() throws Exception {
    addSymbolicLinks();
    String content = whereUsedOfPageOne(new MockRequest());

    assertSubString("<a href=\"PageTwo.ChildPage\">", content);
    assertSubString("<a href=\"SymLink\">", content);
    assertSubString("<a href=\"LinkingPage\">", content);
  }

  @Test
  public void symbolicLinksAreSkippedWhenConfigured() throws Exception {
    makeContext(propertiesWith("WhereUsed.includeSymLinks", "false"));
    addSymbolicLinks();
    String content = whereUsedOfPageOne(new MockRequest());

    assertSubString("<a href=\"PageTwo.ChildPage\">", content);
    assertDoesntHaveRegexp("href=\"SymLink\"", content);
    assertSubString("<a href=\"LinkingPage\">", content);
  }

  @Test
  public void searchPropertyDoesNotSkipSymbolicLinks() throws Exception {
    makeContext(propertiesWith("Search.includeSymLinks", "false"));
    addSymbolicLinks();
    String content = whereUsedOfPageOne(new MockRequest());

    assertSubString("<a href=\"SymLink\">", content);
  }

  @Test
  public void symbolicLinksAreSkippedOnRequest() throws Exception {
    addSymbolicLinks();
    MockRequest request = new MockRequest();
    request.addInput("includeSymLinks", "false");
    String content = whereUsedOfPageOne(request);

    assertSubString("<a href=\"PageTwo.ChildPage\">", content);
    assertDoesntHaveRegexp("href=\"SymLink\"", content);
  }

  @Test
  public void symbolicLinksAreFollowedOnRequestAlthoughConfiguredToSkip() throws Exception {
    makeContext(propertiesWith("WhereUsed.includeSymLinks", "false"));
    addSymbolicLinks();
    MockRequest request = new MockRequest();
    request.addInput("includeSymLinks", "true");
    String content = whereUsedOfPageOne(request);

    assertSubString("<a href=\"SymLink\">", content);
  }

  private String whereUsedOfPageOne(MockRequest request) throws Exception {
    request.setResource("PageOne");
    request.addInput(Request.NOCHUNK, "");
    Response response = new WhereUsedResponder().makeResponse(context, request);
    MockResponseSender sender = new MockResponseSender();
    response.sendTo(sender);
    assertEquals(200, response.getStatus());
    return sender.sentData();
  }

  private static Properties propertiesWith(String name, String value) {
    Properties properties = new Properties();
    properties.setProperty(name, value);
    return properties;
  }

  /**
   * DeepPage.TargetPage refers to its sibling PageOne, which does not exist. Reached via the link SymLink on the root
   * it refers to .PageOne, so it is only found when symbolic links are followed. LinkingPage links to PageOne itself,
   * which is found either way.
   */
  private void addSymbolicLinks() {
    WikiPage root = context.getRootPage();
    WikiPageUtil.addPage(root, PathParser.parse("DeepPage.TargetPage"), "uses PageOne");
    addSymbolicLink(root, "SymLink", ".DeepPage.TargetPage");
    addSymbolicLink(WikiPageUtil.addPage(root, PathParser.parse("LinkingPage"), "no references"), "ToPageOne", ".PageOne");
  }

  private static void addSymbolicLink(WikiPage page, String linkName, String linkPath) {
    PageData data = page.getData();
    data.getProperties().set(SymbolicPage.PROPERTY_NAME).set(linkName, linkPath);
    page.commit(data);
  }
}
