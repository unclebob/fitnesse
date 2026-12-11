package fitnesse.wiki;

/**
 * Skips symbolic links to pages of the same wiki, and the pages below them: those pages are reached by their real path
 * anyway. Symbolic links to a wiki elsewhere on the file system (<code>file:</code> links) are followed, because their
 * pages can only be reached through the link. Everything below such a link is followed as well, including the symbolic
 * links defined in that other wiki.
 */
public class InternalSymbolicLinkPruningStrategy implements PagePruningStrategy {
  private final WikiPage startPage;

  /**
   * @param startPage the page the traversal starts at, which is not skipped even if it is a symbolic link.
   */
  public InternalSymbolicLinkPruningStrategy(WikiPage startPage) {
    this.startPage = startPage;
  }

  @Override
  public boolean skipPageAndChildren(WikiPage page) {
    return page != startPage && page.isSymbolicLink() && isInSameWiki(page);
  }

  private static boolean isInSameWiki(WikiPage symbolicLink) {
    // the root of another wiki may have the same name, so compare the instances, not with equals()
    return symbolicLink.getRealPage().getPageCrawler().getRoot() == symbolicLink.getPageCrawler().getRoot();
  }
}
