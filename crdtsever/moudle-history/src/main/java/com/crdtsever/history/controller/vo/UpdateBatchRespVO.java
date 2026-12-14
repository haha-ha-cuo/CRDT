package com.crdtsever.history.controller.vo;

import java.util.List;

public record UpdateBatchRespVO(List<UpdateRespVO> items, long latestSeq, long generation) {}
