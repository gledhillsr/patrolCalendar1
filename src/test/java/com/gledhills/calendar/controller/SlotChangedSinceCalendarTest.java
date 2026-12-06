package com.gledhills.calendar.controller;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.junit.jupiter.SpringExtension;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * ChangeShiftAssignments says so when the slot no longer holds who the member's calendar showed.
 *
 * <p>The case behind it: in the sign-up rush a member clicked a slot that was empty on her calendar,
 * someone had taken it ten seconds earlier, the page offered "Replace (them) with someone else", and
 * she bumped them without noticing the name. The calendar link carries {@code shown} - who it drew
 * there - and this page compares it with who is there now.
 *
 * <p>7 November 2024 in Sample (a Thursday) has 333333 in the second slot of its first shift, marked
 * as a missed shift - which also checks that the marker is not mistaken for a change of occupant.
 */
@ExtendWith(SpringExtension.class)
@SpringBootTest
class SlotChangedSinceCalendarTest {

  private static final String DIRECTOR_ID = "123456";
  private static final String BROWSER =
    "Mozilla/5.0 (Macintosh; Intel Mac OS X 10_15_7) AppleWebKit/537.36 Chrome/120.0 Safari/537.36";
  private static final String NOTICE = "That shift assignment has changed since you loaded the page.";

  @Autowired
  private WebApplicationContext webApplicationContext;

  private MockMvc mockMvc;

  @BeforeEach
  void setUp() {
    mockMvc = MockMvcBuilders.webAppContextSetup(webApplicationContext).build();
  }

  @Test
  void aSlotTakenSinceTheCalendarWasDrawnIsCalledOut() throws Exception {
    String occupant = occupant();
    String page = page("0");

    assertTrue(page.contains(NOTICE), "the member saw an empty slot and must be told it is taken");
    assertTrue(page.contains("<title>Shift Assignment Changed</title>"), "the shared conflict page");
    assertFalse(page.contains("type=\"radio\""), "no choices may be offered on a changed slot");
    assertTrue(page.contains("/calendar-1/MonthCalendar?resort=Sample&amp;month=10&amp;year=2024&amp;ID=123456"),
               "the way back is this month's calendar");
    assertNotEquals("0", occupant, "the fixture slot must be occupied for this test to mean anything");
  }

  @Test
  void aSlotNowHoldingSomebodyElseIsAConflictToo() throws Exception {
    String page = page("1");   //not a real member, but not the occupant either

    assertTrue(page.contains(NOTICE));
  }

  @Test
  void anUnchangedSlotSaysNothingAndKeepsTheDefault() throws Exception {
    String page = page(occupant());

    assertFalse(page.contains(NOTICE));
    assertTrue(hasACheckedRadio(page), "an unchanged slot keeps its usual choices and default");
  }

  /** The missed-shift marker is not a change of occupant. */
  @Test
  void aMissedShiftMarkerIsNotAChange() throws Exception {
    assertFalse(page("-" + occupant()).contains(NOTICE));
  }

  /** Bookmarks and pages drawn before this change carry no shown value; they get no notice. */
  @Test
  void aLinkWithoutShownSaysNothing() throws Exception {
    assertFalse(page(null).contains(NOTICE));
    assertFalse(page("abc").contains(NOTICE));
  }

  private String occupant() throws Exception {
    Matcher m = Pattern.compile("name=\"selectedID\" value=\"(-?\\d+)\"").matcher(page(null));
    assertTrue(m.find(), "the form should carry the slot's occupant");
    return m.group(1);
  }

  private static boolean hasACheckedRadio(String page) {
    return Pattern.compile("type=\"radio\"[^>]*checked").matcher(page).find();
  }

  private String page(String shown) throws Exception {
    MockHttpSession session = new MockHttpSession();
    session.setAttribute("loggedInUserId", DIRECTOR_ID);
    session.setAttribute("loggedInResort", "Sample");

    MockHttpServletRequestBuilder request = get("/ChangeShiftAssignments")
      .param("resort", "Sample").param("ID", DIRECTOR_ID)
      .param("dayOfWeek", "4").param("date", "7").param("month", "10").param("year", "2024")
      .param("pos", "1").param("index", "1")
      .header("User-Agent", BROWSER).session(session);
    if (shown != null) {
      request = request.param("shown", shown);
    }
    return mockMvc.perform(request).andExpect(status().isOk())
                  .andReturn().getResponse().getContentAsString();
  }
}
