package com.gledhills.calendar.controller;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.junit.jupiter.SpringExtension;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

/**
 * "Replace with someone else" when no patroller was picked.
 *
 * <p>A {@code <select size="10">} posts <b>nothing</b> until an option is clicked, so a director
 * who chose the radio button but never touched the list submitted a form with {@code listName}
 * absent. The server logged "member not found: null" - describing the wrong problem, at ERROR -
 * and redirected to the month calendar with no message, so nothing happened and nothing said so.
 * Seven times in a week, never reported, because it just looks like the button does not work.
 */
@ExtendWith(SpringExtension.class)
@SpringBootTest
class ReplaceWithSomeoneElseTest {

  private static final String DIRECTOR_ID = "123456";
  /** 13 November 2024, shift group 1, slot 1 - the same occupied slot the other tests use. */
  private static final String SLOT_DATE = "2024-11-13";
  private static final int SLOT_POS = 1;
  private static final int SLOT_INDEX = 1;

  private static final String BROWSER =
    "Mozilla/5.0 (Macintosh; Intel Mac OS X 10_15_7) AppleWebKit/537.36 Chrome/120.0 Safari/537.36";

  @Autowired
  private WebApplicationContext webApplicationContext;

  private MockMvc mockMvc;

  @BeforeEach
  void setUp() {
    mockMvc = MockMvcBuilders.webAppContextSetup(webApplicationContext).build();
  }

  /**
   * The director goes back to the shift they were editing, with the roster list still in front of
   * them - not out to the calendar, which reads as "that worked" when nothing happened.
   */
  @Test
  void submittingWithNoNameChosenReturnsToTheShift() throws Exception {
    MvcResult result = postReplace(null);

    String redirect = result.getResponse().getRedirectedUrl();
    assertNotNull(redirect, "it should redirect somewhere");
    assertTrue(redirect.contains("ChangeShiftAssignments"),
               "back to the shift, so the list is still there: " + redirect);
    assertFalse(redirect.contains("MonthCalendar"),
                "not to the calendar, which would look like success: " + redirect);
  }

  /** An empty string is the same case as an absent parameter and must behave the same. */
  @Test
  void anEmptyNameIsTreatedTheSameWay() throws Exception {
    String redirect = postReplace("").getResponse().getRedirectedUrl();

    assertNotNull(redirect);
    assertTrue(redirect.contains("ChangeShiftAssignments"), redirect);
  }

  /** The redirect has to carry enough to rebuild the page, or the director lands on an error. */
  @Test
  void theRedirectCarriesEnoughToRebuildThePage() throws Exception {
    String redirect = postReplace(null).getResponse().getRedirectedUrl();

    for (String param : new String[] {"resort=", "date=", "month=", "year=", "pos=", "index=", "ID="}) {
      assertTrue(redirect.contains(param), "missing " + param + " in: " + redirect);
    }
  }

  /**
   * The browser stops it before any of the above. Worth asserting because the handler is on the
   * form's onsubmit and silently does nothing if dialogs.js was never loaded - which was the case
   * on this page until now.
   */
  @Test
  void thePageChecksBeforeSubmittingAndCanShowTheMessage() throws Exception {
    String page = mockMvc.perform(get("/ChangeShiftAssignments")
                                    .param("resort", "Sample")
                                    .param("ID", DIRECTOR_ID)
                                    .param("dayOfWeek", "4")
                                    .param("date", "13")
                                    .param("month", "10")
                                    .param("year", "2024")
                                    .param("pos", "1")
                                    .param("index", "1")
                                    .header("User-Agent", BROWSER)
                                    .session(directorSession()))
                         .andReturn().getResponse().getContentAsString();

    assertTrue(page.contains("replacementNameChosen"), "the check should be wired to the form");
    assertTrue(page.contains("onsubmit=\"return replacementNameChosen();\""),
               "and actually bound to onsubmit: " + page.substring(page.indexOf("<form")));
    assertTrue(page.contains("dialogs.js"),
               "dialogs.js must be loaded or showMessageDialog is undefined and the form posts anyway");
  }

  private MvcResult postReplace(String listName) throws Exception {
    //selectedID is the occupant the submitter SAW. Pass anything else and the optimistic
    //concurrency check returns the shift-conflict page before this branch is reached - which
    //cost me a confused half hour, so: read it rather than assume it.
    var request = post("/ProcessChangeShiftAssignments")
      .param("resort", "Sample")
      .param("transaction", "replaceWithSomeoneElse")
      .param("submitterID", DIRECTOR_ID)
      .param("date1", SLOT_DATE + "_" + SLOT_INDEX)
      .param("pos1", String.valueOf(SLOT_POS))
      .param("index1", String.valueOf(SLOT_INDEX))
      .param("selectedID", occupantOfTheSlot())
      .header("User-Agent", BROWSER)
      .session(directorSession());

    if (listName != null) {
      request = request.param("listName", listName);
    }
    return mockMvc.perform(request).andReturn();
  }

  /** Whoever currently holds the fixture slot, read rather than assumed. */
  private String occupantOfTheSlot() {
    org.springframework.mock.web.MockHttpServletRequest request =
      new org.springframework.mock.web.MockHttpServletRequest();
    request.setSession(directorSession());
    javax.servlet.http.HttpServletRequest javaxRequest = ServletAdapter.toJavaxRequest(request);
    com.gledhills.calendar.utils.Logger log =
      new com.gledhills.calendar.utils.Logger(ReplaceWithSomeoneElseTest.class, javaxRequest,
                                              "GET", "Sample",
                                              com.gledhills.calendar.utils.Logger.INFO);
    com.gledhills.calendar.utils.PatrolData patrolData =
      new com.gledhills.calendar.utils.PatrolData(
        "Sample", new com.gledhills.calendar.utils.SessionData(javaxRequest, null, log), log);
    try {
      var groups = patrolData.readSortedAssignments(2024, 11, 13);
      if (groups == null || groups.size() < SLOT_POS) {
        return "0";
      }
      String id = groups.get(SLOT_POS - 1).getPosID(SLOT_INDEX);
      return id == null || id.isEmpty() ? "0" : id;
    }
    finally {
      patrolData.close();
    }
  }

  private MockHttpSession directorSession() {
    MockHttpSession session = new MockHttpSession();
    session.setAttribute("loggedInUserId", DIRECTOR_ID);
    session.setAttribute("loggedInResort", "Sample");
    return session;
  }
}
