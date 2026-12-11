package fitnesse.wiki;

import fitnesse.wiki.fs.InMemoryPage;
import org.junit.Before;
import org.junit.Test;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class InternalSymbolicLinkPruningStrategyTest {
  private WikiPage root;
  private WikiPage linkingPage;
  private WikiPage internalLink;

  @Before
  public void setUp() {
    root = InMemoryPage.makeRoot("RooT");
    linkingPage = WikiPageUtil.addPage(root, PathParser.parse("LinkingPage"), "");
    WikiPage linkedPage = WikiPageUtil.addPage(root, PathParser.parse("LinkedPage"), "");
    WikiPageUtil.addPage(linkedPage, PathParser.parse("ChildPage"), "");
    internalLink = new SymbolicPage("SymLink", linkedPage, linkingPage);
  }

  @Test
  public void skipsSymbolicLinkToPageOfSameWiki() {
    assertTrue(new InternalSymbolicLinkPruningStrategy(root).skipPageAndChildren(internalLink));
  }

  @Test
  public void followsSymbolicLinkToOtherWiki() {
    // a wiki elsewhere on the file system, its root may even have the same name
    WikiPage otherRoot = InMemoryPage.makeRoot("RooT");
    WikiPage externalLink = new SymbolicPage("ExternalLink", otherRoot, linkingPage);

    assertFalse(new InternalSymbolicLinkPruningStrategy(root).skipPageAndChildren(externalLink));
  }

  @Test
  public void followsSymbolicLinksInsideOtherWiki() {
    WikiPage otherRoot = InMemoryPage.makeRoot("OtherRoot");
    WikiPageUtil.addPage(otherRoot, PathParser.parse("OtherLinkedPage"), "");
    WikiPage otherLinkingPage = WikiPageUtil.addPage(otherRoot, PathParser.parse("OtherLinkingPage"), "");
    PageData data = otherLinkingPage.getData();
    data.getProperties().set(SymbolicPage.PROPERTY_NAME).set("OtherLink", ".OtherLinkedPage");
    otherLinkingPage.commit(data);
    WikiPage externalLink = new SymbolicPage("ExternalLink", otherRoot, linkingPage);

    WikiPage linkInsideOtherWiki = externalLink.getChildPage("OtherLinkingPage").getChildPage("OtherLink");

    assertTrue(linkInsideOtherWiki.isSymbolicLink());
    assertFalse(new InternalSymbolicLinkPruningStrategy(root).skipPageAndChildren(linkInsideOtherWiki));
  }

  @Test
  public void doesNotSkipRealPages() {
    PagePruningStrategy strategy = new InternalSymbolicLinkPruningStrategy(root);
    assertFalse(strategy.skipPageAndChildren(root));
    assertFalse(strategy.skipPageAndChildren(linkingPage));
  }

  @Test
  public void doesNotSkipSymbolicLinkItStartsAt() {
    assertFalse(new InternalSymbolicLinkPruningStrategy(internalLink).skipPageAndChildren(internalLink));
  }
}
