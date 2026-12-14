package fitnesse.wiki.search;

import fitnesse.wiki.PagePruningStrategy;
import fitnesse.wiki.WikiPage;

public interface PageFinder {

  void search(WikiPage page);

  /**
   * Searches like {@link #search(WikiPage)}, but leaves out the pages the strategy prunes, and the pages below them.
   * Finders that do not support pruning search all pages, which is what this default does.
   */
  default void search(WikiPage page, PagePruningStrategy strategy) {
    search(page);
  }

}
