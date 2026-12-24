package mc.venyx.engine;

import java.nio.file.*;
import java.sql.*;
import java.time.*;
import java.util.*;

final class Db implements AutoCloseable {
    interface Task {void run() throws Exception;}
    final Connection c;
    final List<Runnable> after=new ArrayList<>();
    Db(Path file)throws Exception{
        Files.createDirectories(file.getParent());
        Class.forName("org.sqlite.JDBC");
        c=DriverManager.getConnection("jdbc:sqlite:"+file);
        try(var st=c.createStatement()){
            st.execute("PRAGMA busy_timeout=5000");
            st.execute("PRAGMA journal_mode=WAL");
            st.execute("PRAGMA synchronous=NORMAL");
            if(number("PRAGMA user_version")>1)throw new SQLException("Schema più recente del plugin");
            st.execute("CREATE TABLE IF NOT EXISTS score(owner TEXT,k TEXT,n INTEGER NOT NULL,PRIMARY KEY(owner,k))");
            st.execute("CREATE INDEX IF NOT EXISTS by_score ON score(k,n DESC)");
            st.execute("CREATE TABLE IF NOT EXISTS names(id TEXT PRIMARY KEY,label TEXT COLLATE NOCASE)");
            st.execute("CREATE TABLE IF NOT EXISTS prizes(id INTEGER PRIMARY KEY,owner TEXT,k TEXT,amount INTEGER,state INTEGER DEFAULT 0,UNIQUE(owner,k))");
            st.execute("CREATE TABLE IF NOT EXISTS flags(id TEXT PRIMARY KEY,until_ms INTEGER)");
            st.execute("CREATE INDEX IF NOT EXISTS expires ON flags(until_ms)");
            st.execute("PRAGMA user_version=1");
        }catch(Exception e){c.close();throw e;}
    }
    void atomic(Task task)throws Exception{
        after.clear();
        try(var s=c.createStatement()){
            s.execute("BEGIN IMMEDIATE");
            try{task.run();s.execute("COMMIT");}
            catch(Exception e){after.clear();s.execute("ROLLBACK");throw e;}
        }
        for(var r:after)r.run();
        after.clear();
    }
    PreparedStatement bind(String sql,Object... args)throws SQLException{
        var q=c.prepareStatement(sql);
        for(int i=0;i<args.length;i++)q.setObject(i+1,args[i]);
        return q;
    }
    int exec(String sql,Object... args)throws SQLException{
        try(var q=bind(sql,args)){return q.executeUpdate();}
    }
    List<String[]> rows(String sql,Object... args)throws SQLException{
        List<String[]> out=new ArrayList<>();
        try(var q=bind(sql,args);var r=q.executeQuery()){
            int n=r.getMetaData().getColumnCount();
            while(r.next()){
                String[] row=new String[n];
                for(int i=0;i<n;i++)row[i]=r.getString(i+1);
                out.add(row);
            }
        }
        return out;
    }
    String str(String sql,Object... args)throws SQLException{
        var list=rows(sql,args);
        return list.isEmpty()||list.getFirst()[0]==null?"":list.getFirst()[0];
    }
    long number(String sql,Object... args)throws SQLException{
        var v=str(sql,args);return v.isEmpty()?0:Long.parseLong(v);
    }
    long get(String u,String k)throws SQLException{return number("SELECT n FROM score WHERE owner=? AND k=?",u,k);}
    void set(String u,String k,long v)throws SQLException{
        exec("INSERT INTO score VALUES(?,?,?) ON CONFLICT(owner,k) DO UPDATE SET n=excluded.n",u,k,v);
    }
    long add(String u,String k,long delta)throws SQLException{
        long n=Math.addExact(get(u,k),delta);set(u,k,n);return n;
    }
    boolean first(String id,long ttl)throws SQLException{
        long now=System.currentTimeMillis();
        return exec("INSERT INTO flags VALUES(?,?) ON CONFLICT(id) DO UPDATE SET until_ms=excluded.until_ms WHERE until_ms<=?",id,now+ttl,now)==1;
    }
    boolean award(String u,String k,int amount)throws SQLException{
        return amount>0&&exec("INSERT OR IGNORE INTO prizes(owner,k,amount) VALUES(?,?,?)",u,k,amount)==1;
    }
    static String period(String type,LocalDate d){
        return type+"."+switch(type){
            case "day" -> d;
            case "week" -> d.minusDays(d.getDayOfWeek().getValue()-1L);
            case "month" -> d.withDayOfMonth(1);
            default -> throw new IllegalArgumentException(type);
        };
    }
    public void close()throws SQLException{c.close();}
}
