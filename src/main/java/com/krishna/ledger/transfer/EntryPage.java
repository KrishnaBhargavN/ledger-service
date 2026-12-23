package com.krishna.ledger.transfer;

import java.util.List;

public record EntryPage(List<EntryResponse> entries, Long nextBefore) {
}
