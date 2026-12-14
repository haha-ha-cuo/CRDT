package com.crdtsever.history.api.dto;

import java.util.List;

public record UpdateBatch(List<UpdateInfo> items, long latestSeq, long generation) {}
