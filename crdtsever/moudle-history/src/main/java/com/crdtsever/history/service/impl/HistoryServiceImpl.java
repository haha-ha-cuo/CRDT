package com.crdtsever.history.service.impl;

import com.crdtsever.file.api.DocumentAccess;
import com.crdtsever.history.api.dto.HistoryAccess;
import com.crdtsever.history.api.dto.RestoreResult;
import com.crdtsever.history.api.dto.SnapshotHead;
import com.crdtsever.history.api.dto.SnapshotInfo;
import com.crdtsever.history.api.dto.UpdateBatch;
import com.crdtsever.history.api.dto.VersionDetail;
import com.crdtsever.history.api.dto.VersionInfo;
import com.crdtsever.history.api.dto.VersionPage;
import com.crdtsever.history.convert.HistoryConvert;
import com.crdtsever.history.repository.HistoryRepository;
import com.crdtsever.history.repository.VersionRepository;
import com.crdtsever.history.repository.dataobject.DocumentSnapshotDO;
import com.crdtsever.history.repository.dataobject.DocumentStateDO;
import com.crdtsever.history.repository.dataobject.DocumentUpdateDO;
import com.crdtsever.history.repository.dataobject.DocumentVersionDO;
import com.crdtsever.history.service.HistoryService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.Arrays;
import java.util.UUID;

import static org.springframework.http.HttpStatus.*;

@Service
@Transactional(readOnly = true)
public class HistoryServiceImpl implements HistoryService {
    private final DocumentAccess documents;
    private final HistoryRepository history;
    private final VersionRepository versions;

    public HistoryServiceImpl(DocumentAccess documents, HistoryRepository history, VersionRepository versions) {
        this.documents = documents;
        this.history = history;
        this.versions = versions;
    }

    @Override
    public VersionPage versions(HistoryAccess access, int page, int pageSize) {
        requireRead(access);
        if (page < 1 || pageSize < 1 || pageSize > 100) {
            throw new ResponseStatusException(BAD_REQUEST, "分页参数不合法");
        }
        var items = versions.list(access.documentId(), page, pageSize).stream().map(HistoryConvert::version).toList();
        return new VersionPage(items, versions.count(access.documentId()), page, pageSize);
    }

    @Override
    public VersionDetail version(HistoryAccess access, String versionId) {
        requireRead(access);
        String id = access.documentId();
        DocumentVersionDO version = findVersion(id, versionId);
        DocumentSnapshotDO base = history.snapshot(id, version.snapshotId());
        var updates = history.updates(id, base.throughSeq(), version.throughSeq(), Integer.MAX_VALUE);
        return new VersionDetail(HistoryConvert.version(version), HistoryConvert.snapshot(base),
                HistoryConvert.updates(updates));
    }

    @Override
    @Transactional
    public VersionInfo save(HistoryAccess access, String name) {
        lockForWrite(access);
        String title = name == null ? "" : name.strip();
        if (title.isEmpty() || title.codePointCount(0, title.length()) > 120) {
            throw new ResponseStatusException(BAD_REQUEST, "版本名称须为 1–120 个字符");
        }
        return saveVersion(access, title, history.state(access.documentId()).latestSeq());
    }

    @Override
    @Transactional
    public RestoreResult restore(HistoryAccess access, String versionId) {
        String id = access.documentId();
        documents.lockOwnedDocument(id, access.userId());
        DocumentVersionDO target = findVersion(id, versionId);
        DocumentStateDO state = history.state(id);
        VersionInfo backup = saveVersion(access, "恢复前备份", state.latestSeq());
        DocumentSnapshotDO base = history.snapshot(id, target.snapshotId());
        long generation = state.latestSeq() + 1;
        history.saveSnapshot(id, generation, base.encodingVersion(), base.snapshot());
        int count = history.replay(id, base.throughSeq(), target.throughSeq(), generation);
        if (count != target.throughSeq() - base.throughSeq()) {
            throw new IllegalStateException("版本增量不完整");
        }
        history.advance(id, generation + count, generation);
        return new RestoreResult(backup.versionId(), generation, generation + count);
    }

    @Override
    public SnapshotHead latest(HistoryAccess access) {
        requireRead(access);
        String id = access.documentId();
        var snapshot = history.latest(id).map(HistoryConvert::snapshot).orElse(new SnapshotInfo(0, 1, null));
        return new SnapshotHead(history.state(id).generation(), snapshot);
    }

    @Override
    public UpdateBatch updates(HistoryAccess access, long afterSeq) {
        requireRead(access);
        if (afterSeq < 0) {
            throw new ResponseStatusException(BAD_REQUEST, "增量起始序号不合法");
        }
        DocumentStateDO state = history.state(access.documentId());
        if (afterSeq < state.generation() || afterSeq > state.latestSeq()) {
            throw new ResponseStatusException(CONFLICT, "请重新加载最新快照");
        }
        var rows = history.updates(access.documentId(), afterSeq, state.latestSeq(), 100);
        return new UpdateBatch(HistoryConvert.updates(rows), state.latestSeq(), state.generation());
    }

    @Override
    @Transactional
    public long append(HistoryAccess access, String updateId, String userId, byte[] update, long generation) {
        if (!access.userId().equals(userId)) {
            throw new ResponseStatusException(FORBIDDEN, "提交者与登录用户不一致");
        }
        if (updateId == null || updateId.isBlank() || updateId.length() > 128
                || !updateId.equals(updateId.strip()) || updateId.startsWith("restore:")) {
            throw new ResponseStatusException(BAD_REQUEST, "更新标识不合法");
        }
        lockForWrite(access);
        String id = access.documentId();
        var existing = history.findUpdate(id, updateId);
        if (existing.isPresent()) {
            DocumentUpdateDO saved = existing.get();
            if (!saved.userId().equals(userId) || !Arrays.equals(saved.update(), update)) {
                throw new ResponseStatusException(CONFLICT, "更新标识已用于其他数据");
            }
            return saved.seq();
        }
        DocumentStateDO state = currentState(id, generation);
        long seq = state.latestSeq() + 1;
        history.append(id, new DocumentUpdateDO(seq, updateId, userId, update));
        history.advance(id, seq, state.generation());
        return seq;
    }

    @Override
    @Transactional
    public SnapshotHead snapshot(HistoryAccess access, Long throughSeq, Integer encodingVersion, byte[] data,
                                 long generation) {
        if (throughSeq == null || throughSeq < 0 || encodingVersion == null || encodingVersion < 1) {
            throw new ResponseStatusException(BAD_REQUEST, "快照序号或编码版本不合法");
        }
        lockForWrite(access);
        String id = access.documentId();
        DocumentStateDO state = currentState(id, generation);
        var previous = history.latest(id).orElse(null);
        if (throughSeq > state.latestSeq() || throughSeq < state.generation()
                || previous != null && throughSeq < previous.throughSeq()) {
            throw new ResponseStatusException(CONFLICT, "快照序号超出有效范围");
        }
        if (previous != null && throughSeq == previous.throughSeq() && previous.snapshot() != null) {
            if (encodingVersion != previous.encodingVersion() || !Arrays.equals(data, previous.snapshot())) {
                throw new ResponseStatusException(CONFLICT, "该序号已有不同快照");
            }
        } else {
            history.saveSnapshot(id, throughSeq, encodingVersion, data);
        }
        return new SnapshotHead(generation, new SnapshotInfo(throughSeq, encodingVersion, data));
    }

    private VersionInfo saveVersion(HistoryAccess access, String name, long throughSeq) {
        String id = access.documentId();
        DocumentSnapshotDO base = history.latest(id).orElseGet(() -> {
            history.saveSnapshot(id, 0, 1, null);
            return history.latest(id).orElseThrow();
        });
        String versionId = UUID.randomUUID().toString();
        versions.save(versionId, base.snapshotId(), throughSeq, name, access.userId());
        return HistoryConvert.version(findVersion(id, versionId));
    }

    private DocumentVersionDO findVersion(String id, String versionId) {
        return versions.find(id, versionId).orElseThrow(() -> new ResponseStatusException(NOT_FOUND, "版本不存在"));
    }

    private DocumentStateDO currentState(String id, long generation) {
        DocumentStateDO state = history.state(id);
        if (state.generation() != generation) {
            throw new ResponseStatusException(CONFLICT, "文档已恢复，请重新加载最新快照");
        }
        return state;
    }

    private void requireRead(HistoryAccess access) {
        documents.requireActive(access.documentId(), access.userId(), access.documentToken());
    }

    private void lockForWrite(HistoryAccess access) {
        var doc = documents.lockActive(access.documentId(), access.userId(), access.documentToken());
        if (!"owner".equals(doc.role()) && !"edit".equals(doc.role())) {
            throw new ResponseStatusException(FORBIDDEN, "没有文档编辑权限");
        }
    }
}
