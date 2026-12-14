package fitnesse.wiki.refactoring;

import fitnesse.wiki.InternalSymbolicLinkPruningStrategy;
import fitnesse.wiki.PageData;
import fitnesse.wiki.PathParser;
import fitnesse.wiki.SymbolicPage;
import fitnesse.wiki.WikiPage;
import fitnesse.wiki.WikiPageUtil;
import fitnesse.wiki.fs.InMemoryPage;
import fitnesse.wiki.fs.MemoryFileSystem;
import org.junit.Before;
import org.junit.Test;

import java.io.File;
import java.io.IOException;

import static org.junit.Assert.assertEquals;

public class ReferenceRenamingTraverserTest {
  private MemoryFileSystem fileSystem;
  private WikiPage root;
  private WikiPage pageOne;
  private WikiPage target;

  /**
   * Deep.Target refers to its sibling Deep.PageOne. Reached via the link SymLink on the root, the same reference
   * means .PageOne.
   */
  @Before
  public void setUp() {
    fileSystem = new MemoryFileSystem();
    root = InMemoryPage.makeRoot("RooT", fileSystem);
    pageOne = WikiPageUtil.addPage(root, PathParser.parse("PageOne"), "top");
    WikiPageUtil.addPage(root, PathParser.parse("Deep.PageOne"), "deep");
    target = WikiPageUtil.addPage(root, PathParser.parse("Deep.Target"), "see PageOne");
    addSymbolicLink(root, "SymLink", ".Deep.Target");
  }

  @Test
  public void followsAllSymbolicLinksByDefault() {
    ReferenceRenamingTraverser.renameReferences(root, new PageReferenceRenamer(pageOne, "NewName"));

    // changed via the link, although at its real place the reference is to Deep.PageOne
    assertEquals("see NewName", target.getData().getContent());
  }

  @Test
  public void skipsSymbolicLinksToPagesOfSameWiki() {
    WikiPage other = WikiPageUtil.addPage(root, PathParser.parse("OtherPage"), "see .PageOne");

    renameReferencesSkippingInternalLinks();

    assertEquals("see PageOne", target.getData().getContent());
    assertEquals("see .NewName", other.getData().getContent());
  }

  @Test
  public void followsSymbolicLinksToOtherWikis() throws IOException {
    fileSystem.makeDirectory(new File("testDir").getCanonicalFile());
    fileSystem.makeDirectory(new File("testDir/ExternalRoot").getCanonicalFile());
    WikiPage linkingPage = WikiPageUtil.addPage(root, PathParser.parse("LinkingPage"), "");
    addSymbolicLink(linkingPage, "ExternalLink", "file://testDir/ExternalRoot");
    WikiPage externalRoot = linkingPage.getChildPage("ExternalLink").getRealPage();
    WikiPage externalPage = WikiPageUtil.addPage(externalRoot, PathParser.parse("ExternalPage"), "see .PageOne");

    renameReferencesSkippingInternalLinks();

    assertEquals("see .NewName", externalPage.getData().getContent());
  }

  private void renameReferencesSkippingInternalLinks() {
    ReferenceRenamingTraverser.renameReferences(root, new PageReferenceRenamer(pageOne, "NewName"),
      new InternalSymbolicLinkPruningStrategy(root));
  }

  private static void addSymbolicLink(WikiPage page, String linkName, String linkPath) {
    PageData data = page.getData();
    data.getProperties().set(SymbolicPage.PROPERTY_NAME).set(linkName, linkPath);
    page.commit(data);
  }
}
