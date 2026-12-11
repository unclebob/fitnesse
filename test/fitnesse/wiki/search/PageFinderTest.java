package fitnesse.wiki.search;

import fitnesse.wiki.SymbolicLinkPruningStrategy;
import fitnesse.wiki.WikiPage;
import fitnesse.wiki.fs.InMemoryPage;
import org.junit.Test;

import java.util.ArrayList;
import java.util.List;

import static java.util.Collections.singletonList;
import static org.junit.Assert.assertEquals;

public class PageFinderTest {

  @Test
  public void finderWithoutPruningSearchesAllPages() {
    WikiPage root = InMemoryPage.makeRoot("RooT");
    List<WikiPage> searched = new ArrayList<>();
    PageFinder finder = searched::add;

    finder.search(root, new SymbolicLinkPruningStrategy(root));

    assertEquals(singletonList(root), searched);
  }
}
