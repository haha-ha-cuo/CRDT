package com.crdtsever.file.repository.dataobject;

import java.util.List;

public record DocumentRows(List<DocumentAccessDO> items, long total) {}
