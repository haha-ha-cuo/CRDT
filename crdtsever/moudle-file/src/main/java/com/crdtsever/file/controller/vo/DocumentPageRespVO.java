package com.crdtsever.file.controller.vo;

import java.util.List;

public record DocumentPageRespVO(List<DocumentRespVO> items, long total, int page, int pageSize) {}
