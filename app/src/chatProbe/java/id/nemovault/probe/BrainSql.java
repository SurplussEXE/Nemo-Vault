package id.nemovault.probe;
/** Shared SQL: all reads and mutations are explicitly account/workspace scoped. */
final class BrainSql {
    static final String CREATE="CREATE TABLE memories (owner TEXT NOT NULL,id TEXT NOT NULL,title TEXT NOT NULL,body TEXT NOT NULL,category TEXT NOT NULL,tags TEXT NOT NULL,source TEXT NOT NULL,project TEXT NOT NULL,confidence INTEGER NOT NULL,pinned INTEGER NOT NULL,locked INTEGER NOT NULL,created INTEGER NOT NULL,updated INTEGER NOT NULL,title_norm TEXT NOT NULL,body_norm TEXT NOT NULL,PRIMARY KEY(owner,id),UNIQUE(owner,title_norm,body_norm))";
    static final String FTS="CREATE VIRTUAL TABLE memory_fts USING fts4(owner,memory_id,title,body,tags,category,project,tokenize=unicode61)";
    static final String FTS_INSERT="CREATE TRIGGER memories_ai AFTER INSERT ON memories BEGIN INSERT INTO memory_fts(owner,memory_id,title,body,tags,category,project) VALUES(new.owner,new.id,new.title,new.body,new.tags,new.category,new.project); END";
    static final String FTS_DELETE="CREATE TRIGGER memories_ad AFTER DELETE ON memories BEGIN DELETE FROM memory_fts WHERE owner=old.owner AND memory_id=old.id; END";
    static final String FTS_UPDATE="CREATE TRIGGER memories_au AFTER UPDATE ON memories BEGIN DELETE FROM memory_fts WHERE owner=old.owner AND memory_id=old.id; INSERT INTO memory_fts(owner,memory_id,title,body,tags,category,project) VALUES(new.owner,new.id,new.title,new.body,new.tags,new.category,new.project); END";
    static final String LIST="SELECT m.* FROM memories m WHERE m.owner=? AND (?='' OR m.category=?) ORDER BY m.pinned DESC,m.updated DESC LIMIT ?";
    static final String SEARCH="SELECT m.* FROM memory_fts JOIN memories m ON m.id=memory_fts.memory_id AND m.owner=memory_fts.owner WHERE memory_fts MATCH ? AND m.owner=? AND (?='' OR m.category=?) ORDER BY m.pinned DESC,m.updated DESC LIMIT ?";
    static final String GET="SELECT * FROM memories WHERE owner=? AND id=?";
    static final String CONFLICT="SELECT id,body_norm FROM memories WHERE owner=? AND title_norm=? AND id<>? LIMIT 1";
    static final String EDIT_WHERE="owner=? AND id=? AND locked=0 AND updated=?";
    static final String FLAG_WHERE="owner=? AND id=? AND updated=?";
    static final String DELETE_WHERE="owner=? AND id=? AND locked=0 AND updated=?";
}
