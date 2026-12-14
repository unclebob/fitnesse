package fitnesse.testsystems.fit;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.fail;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import fitnesse.testsystems.TestExecutionException;
import fitnesse.testsystems.TestPage;
import fitnesse.testsystems.TestSummary;
import fitnesse.testsystems.TestSystem;
import fitnesse.testsystems.TestSystemListener;
import org.junit.Before;
import org.junit.Test;
import org.mockito.InOrder;

public class FitTestSystemTest {
  private CommandRunningFitClient client;
  private FitTestSystem testSystem;
  private final List<String> events = new ArrayList<>();

  @Before
  public void setUp() {
    client = mock(CommandRunningFitClient.class);
    testSystem = new FitTestSystem("fit", client);
    testSystem.addTestSystemListener(new TestSystemListener() {
      @Override
      public void testStarted(TestPage testPage) {
        events.add("started " + testPage.getName());
      }

      @Override
      public void testOutputChunk(TestPage testPage, String output) {
        events.add("output " + testPage.getName() + ": " + output);
      }

      @Override
      public void testComplete(TestPage testPage, TestSummary testSummary) {
        events.add("complete " + testPage.getName());
      }

      @Override
      public void testSystemStopped(TestSystem testSystem, Throwable cause) {
        events.add("stopped");
      }
    });
  }

  @Test
  public void pageStartsWhenItIsSentNotWithItsFirstOutput() throws Exception {
    testSystem.runTests(page("PageOne", "<table>one</table>"));

    assertEquals(Arrays.asList("started PageOne"), events);
    verify(client).send("<table>one</table>");

    testSystem.testOutputChunk("first table");
    testSystem.testComplete(new TestSummary(1, 0, 0, 0));

    assertEquals(Arrays.asList("started PageOne", "output PageOne: first table", "complete PageOne"), events);
  }

  @Test
  public void pageSentWhileAnotherRunsStartsWhenThatOneCompletes() throws Exception {
    testSystem.runTests(page("PageOne", "<table>one</table>"));
    testSystem.runTests(page("PageTwo", "<table>two</table>"));

    assertEquals(Arrays.asList("started PageOne"), events);

    testSystem.testOutputChunk("one");
    testSystem.testComplete(new TestSummary());

    assertEquals(Arrays.asList("started PageOne", "output PageOne: one", "complete PageOne", "started PageTwo"), events);

    testSystem.testOutputChunk("two");
    testSystem.testComplete(new TestSummary());

    assertEquals(Arrays.asList("started PageOne", "output PageOne: one", "complete PageOne",
      "started PageTwo", "output PageTwo: two", "complete PageTwo"), events);
  }

  @Test
  public void pageSentAfterAllOthersCompletedStartsAtOnce() throws Exception {
    testSystem.runTests(page("PageOne", "<table>one</table>"));
    testSystem.testComplete(new TestSummary());
    testSystem.runTests(page("PageTwo", "<table>two</table>"));

    assertEquals(Arrays.asList("started PageOne", "complete PageOne", "started PageTwo"), events);
  }

  @Test
  public void pageIsRenderedBeforeItStartsAndStartsBeforeItIsSent() throws Exception {
    TestPage page = page("PageOne", "<table>one</table>");
    TestSystemListener listener = mock(TestSystemListener.class);
    testSystem.addTestSystemListener(listener);

    testSystem.runTests(page);

    InOrder inOrder = inOrder(page, listener, client);
    inOrder.verify(page).getHtml();
    inOrder.verify(listener).testStarted(page);
    inOrder.verify(client).send("<table>one</table>");
  }

  @Test
  public void emptyPageIsSentAsPlaceholder() throws Exception {
    testSystem.runTests(page("EmptyPage", ""));

    assertEquals(Arrays.asList("started EmptyPage"), events);
    verify(client).send("OH NO! This page is empty!");
  }

  @Test
  public void pageThatCannotBeRenderedDoesNotStart() throws Exception {
    TestPage page = page("BrokenPage", null);
    when(page.getHtml()).thenThrow(new IllegalStateException("cannot render"));

    try {
      testSystem.runTests(page);
      fail("expected exception");
    } catch (IllegalStateException e) {
      assertEquals("cannot render", e.getMessage());
    }

    assertEquals(new ArrayList<String>(), events);
    verify(client, never()).send(anyString());
  }

  @Test
  public void pageSentAfterTheTestSystemStoppedDoesNotStartUntilItsOutputArrives() throws Exception {
    testSystem.exceptionOccurred(new IOException("gone"));
    testSystem.exceptionOccurred(new IOException("gone again"));
    testSystem.runTests(page("PageOne", "<table>one</table>"));

    assertEquals(Arrays.asList("stopped"), events);

    testSystem.testOutputChunk("late output");

    assertEquals(Arrays.asList("stopped", "started PageOne", "output PageOne: late output"), events);
  }

  @Test
  public void pageSentBeforeTheTestSystemStoppedDoesNotStartWhenThePageBeforeItCompletes() throws Exception {
    testSystem.runTests(page("PageOne", "<table>one</table>"));
    testSystem.runTests(page("PageTwo", "<table>two</table>"));
    testSystem.exceptionOccurred(new IOException("gone"));
    testSystem.testComplete(new TestSummary());

    assertEquals(Arrays.asList("started PageOne", "stopped", "complete PageOne"), events);
  }

  @Test
  public void nextPageDoesNotStartIfAListenerFailsOnCompletion() throws Exception {
    TestSystemListener listener = mock(TestSystemListener.class);
    TestSummary summary = new TestSummary();
    doThrow(new IllegalStateException("listener failed")).when(listener).testComplete(any(), eq(summary));
    testSystem.addTestSystemListener(listener);
    testSystem.runTests(page("PageOne", "<table>one</table>"));
    testSystem.runTests(page("PageTwo", "<table>two</table>"));

    try {
      testSystem.testComplete(summary);
      fail("expected exception");
    } catch (IllegalStateException e) {
      assertEquals("listener failed", e.getMessage());
    }

    assertEquals(Arrays.asList("started PageOne", "complete PageOne"), events);
  }

  @Test
  public void killedTestSystemDoesNotStartTheNextPage() throws Exception {
    testSystem.runTests(page("PageOne", "<table>one</table>"));
    testSystem.runTests(page("PageTwo", "<table>two</table>"));
    testSystem.kill();
    testSystem.testComplete(new TestSummary());

    assertEquals(Arrays.asList("started PageOne", "complete PageOne"), events);
    verify(client).kill();
  }

  @Test
  public void failingSendStopsTheTestSystem() throws Exception {
    doThrow(new IOException("broken pipe")).when(client).send("<table>one</table>");

    try {
      testSystem.runTests(page("PageOne", "<table>one</table>"));
      fail("expected exception");
    } catch (TestExecutionException e) {
      assertSame(IOException.class, e.getCause().getClass());
    }

    assertEquals(Arrays.asList("started PageOne", "stopped"), events);
    verify(client).kill();
  }

  @Test
  public void interruptedSendStopsTheTestSystem() throws Exception {
    doThrow(new InterruptedException()).when(client).send("<table>one</table>");

    try {
      testSystem.runTests(page("PageOne", "<table>one</table>"));
      fail("expected exception");
    } catch (TestExecutionException e) {
      assertSame(InterruptedException.class, e.getCause().getClass());
    } finally {
      Thread.interrupted();
    }

    assertEquals(Arrays.asList("started PageOne", "stopped"), events);
  }

  private static TestPage page(String name, String html) {
    TestPage page = mock(TestPage.class);
    when(page.getName()).thenReturn(name);
    when(page.getHtml()).thenReturn(html);
    return page;
  }
}
