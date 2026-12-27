package pl.asie.computronics;

import li.cil.repack.org.luaj.vm2.Globals;
import li.cil.repack.org.luaj.vm2.lib.jse.JsePlatform;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Objects;

/** Run the actual programs with OC's LuaJ and small OpenOS device doubles. */
class OpenOsTest {
    private static Globals program(String path) throws IOException {
        var lua = JsePlatform.standardGlobals();
        try (var in = Objects.requireNonNull(OpenOsTest.class.getResourceAsStream("/assets/computronics/loot/" + path))) {
            lua.set("run", lua.load(new String(in.readAllBytes(), StandardCharsets.UTF_8), path));
        }
        return lua;
    }

    @Test
    void allWorkstationTabsFitNavigationAndHandleMissingHardware() throws IOException {
        program("computronics/usr/bin/computronics.lua").load("""
            local function noop() end
            local function zero() return 0 end
            local gpu = {
                getResolution=function() return 80, 25 end,
                setBackground=function(c) assert(type(c)=='number') end,
                getBackground=zero, getForeground=zero, getDepth=zero,
                setForeground=noop, fill=noop,
                set=function(x,y,text) assert(type(text)=="string") end
            }
            local hardware = {gpu=gpu}
            hardware.isAvailable=function(k) return hardware[k] ~= nil end
            package.loaded.component = hardware
            package.loaded.unicode = {len=string.len,sub=string.sub}
            package.loaded.term = {clear=noop}
            package.loaded.computer = {uptime=zero, freeMemory=zero, totalMemory=zero}
            local tab=0
            package.loaded.event = {pull=function()
                tab=tab+1
                if tab<=10 then return "touch","screen",2+7*(tab-1),2 end
                if tab<=19 then return "touch","screen",2+7*(tab-11),3 end
                return "key_down","keyboard",113
            end}
            run()
            assert(tab==20)
            local clicks, printed = 0, false
            hardware.control_panel={
                getComponents=function() return {{id=47,x=1,y=1,width=2,height=2,type="button"}} end,
                press=function(id) assert(id==47); clicks=clicks+1; return true end
            }
            gpu.set=function(x,y,text)
                if text:find("Alice",1,true) and text:find("hello",1,true) then printed=true end
            end
            local events = {
                {"touch","screen",30,3}, {"touch","screen",11,11},
                {"touch","screen",30,2}, {"chat_message","source","Alice","hello"},
                {"key_down","keyboard",113}
            }
            hardware.chat_box={}
            package.loaded.event.pull=function() return table.unpack(table.remove(events,1)) end
            run()
            assert(clicks==1 and printed, "panel id / chat signal")
            """, "workstation").call();
    }

    @Test
    void pocketUsesRealResolutionAndFindsHotPluggedModem() throws IOException {
        program("computronics/usr/lib/pocket.lua").load("""
            local component = {}
            component.isAvailable = function(name) return component[name] ~= nil end
            package.loaded.component = component
            local p = run().wrap("ABCD")
            local w, h = p.getResolution()
            assert(w == 32 and h == 12 and not p.clear())
            component.modem = {isWireless=function() return true end, broadcast=function(port, header, id, cmd, x, y, text)
                assert(port==404 and header=="pt" and id=="ABCD" and cmd=="set" and x==32 and y==12 and text=="X")
                return true
            end}
            assert(p.set(32,12,"X"))
            """, "pocket").call();
    }

    @Test
    void relayAcknowledgesOnlyRequestsOnItsOwnPort() throws IOException {
        program("computronics/usr/bin/relay_node.lua").load("""
            local replies, closed = 0, false
            local m = {address="local",open=function() return true end,close=function(p) closed=p==4096 end,
                send=function(addr,port,txt)
                    replies=replies+1
                    return addr=="peer" and port==4096 and txt:match("^PONG_ACK ")
                end}
            package.loaded.component = {isAvailable=function(k) return k=="modem" end,modem=m}
            package.loaded.term = {}
            package.loaded.computer = {uptime=function() return 123 end,freeMemory=function() return 1234 end}
            package.loaded.unicode = {sub=string.sub}
            local events = {
                {"modem_message","local","peer",4096,0,"hello"},
                {"modem_message","local","peer",4096,0,"PONG_ACK echo"},
                {"modem_message","local","peer",404,0,"other"},
                {"key_down","keyboard",113}
            }
            package.loaded.event = {pull=function() return table.unpack(table.remove(events,1)) end}
            print=function() end
            run()
            assert(replies==1 and closed)
            """, "relay").call();
    }

    @Test
    void noScreenDoesNotStartCountdownWithoutSilentMode() throws IOException {
        program("explode/usr/bin/explode.lua").load("""
            local started=false
            package.loaded.component={isAvailable=function() return true end,
                self_destruct={start=function() started=true end}}
            package.loaded.shell={parse=function() return {"10"}, {y=true} end}
            package.loaded.term={isAvailable=function() return false end}
            io.stderr={write=function() end}
            run()
            assert(not started)
            """, "countdown").call();
    }

    @Test
    void tapeHandlesShortWritesTimeoutsAndInvalidOptions() throws IOException {
        program("tape/usr/bin/tape.lua").load("""
            logs={}
            function print(msg) logs[#logs+1]=msg end
            local errors={}
            io.stderr={write=function(self,msg) errors[#errors+1]=msg end}
            local options={y=true}
            local s=0
            local current=0
            local capacity=10
            local function seek(n) local old=current current=math.max(0,math.min(capacity,current+n)) return current-old end
            local function write(str) s=s+#str; seek(#str); return #str end
            local tape={getState=function() return 'stopped' end,isReady=function() return true end, stop=function() return true end, getSize=function() return capacity end, seek=seek, write=write}
            local now=0
            local closed=false
            local reads=0
            local r={finishConnect=function() return true end,response=function() return 200,"OK",{["Content-Length"]={"12"}} end,close=function() closed=true end,read=function(n) reads=reads+1; if reads==1 then return "" else return string.rep("a", n) end end}
            package.loaded.component={list=function() return pairs({drive=true}) end,isAvailable=function() return true end,get=function()return nil end,tape_drive=tape,internet={request=function() return r end}}
            package.loaded.filesystem={size=function()return 7 end}
            package.loaded.shell={resolve=function(p) return p end,parse=function(...)return {...},options end}
            package.loaded.term={getCursor=function()return 0,1 end,setCursor=function()end,write=function()end}
            package.loaded.computer={uptime=function() return now end}
            os.sleep=function(n) now=now+n end
            io.open=function() return {close=r.close,read=function(self,n)return string.rep("b",n)end}end
            run("write","http://test")
            assert(s==10 and current==0 and closed and reads==2,table.concat(errors,","))
            options.b="4"; s=0; closed=false
            run("write","local")
            assert(s==7 and current==0 and closed,table.concat(errors,","))
            options.b="0"; s=0; closed=false
            run("write","local")
            assert(s==0)
            run("wipe")
            assert(s==10 and current==0)
            seek(5); run("stop"); assert(current==0)
            options.address="bad"; run("write","aaa"); assert(s==10)
            options.address=nil; options.b=nil
            r.finishConnect=function() return false end;run("write","http://bad");assert(closed and now>=5)
            r.finishConnect=function() return true end
            closed=false; r.read=function() return "" end;run("write","http://empty");assert(closed and now>=10)
            closed=false; tape.write=function()return 1 end; run("write","local");assert(closed and errors[#errors]:find("Only 1"))
            run("write")
            local component=package.loaded.component
            local single=component.list
            component.list=function() return pairs({a=true,b=true}) end
            tape.write=function()error("wrong tape")end
            run("wipe")
            assert(errors[#errors]:find("Multiple tape drives"))
            component.list=single
            tape.getMediaToken=function() return "original" end
            tape.write=function(bytes,token)
              assert(token=="original")
              return nil,"tape changed"
            end
            run("wipe")
            assert(errors[#errors]:find("tape changed"))
            """, "tape").call();
    }
}
