package com.nourish.meal;

import com.fasterxml.jackson.annotation.JsonUnwrapped;
import java.util.List;

/**
 * A menu item plus whether it is safe for one resident.
 *
 * @JsonUnwrapped puts the item's own fields at the top level of the JSON, next to
 * "safety", instead of nesting them under "item".
 *
 * @param safety         "safe", "warning" or "block"
 * @param safetyWarnings why, in words staff can read
 */
public record MenuItemWithSafety(@JsonUnwrapped MenuItem item, String safety, List<String> safetyWarnings) {}
