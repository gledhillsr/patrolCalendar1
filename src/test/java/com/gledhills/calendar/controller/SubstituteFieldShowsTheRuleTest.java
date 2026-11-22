package com.gledhills.calendar.controller;

import com.gledhills.calendar.store.Roster;
import com.gledhills.calendar.utils.Logger;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * The "Substitute List" select on a patroller's record offers only Y and N. A stored value that is
 * neither matched no option, the browser showed the first one - "Yes" - and the record claimed a
 * member was a substitute while SubList, applying Roster.isOnSubstituteList(), left them off.
 * The record must show what the rule decides.
 */
class SubstituteFieldShowsTheRuleTest {

  @Test
  void aValueTheRuleAcceptsShowsAsYes() {
    for (String value : new String[] {"Y", "y", "yes", " Yes "}) {
      assertEquals("Y", shown(value), "[" + value + "]");
    }
  }

  @Test
  void anythingElseShowsAsNoRatherThanFallingBackToTheFirstOption() {
    for (String value : new String[] {null, "", " ", "N", "no", "1", "true", "S", "Yep"}) {
      assertEquals("N", shown(value), "[" + value + "]");
    }
  }

  private String shown(String stored) {
    Roster member = new Roster(new Logger(Roster.class, null, "TEST", "Sample", Logger.ERROR));
    member.setSub(stored);
    return UpdateInfoController.MemberUpdateForm.populateFromRoster(member).getSubstituteList();
  }
}
