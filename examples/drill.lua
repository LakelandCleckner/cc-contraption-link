-- drill.lua : runs on the computer riding the mining cart.
-- Drives the cart forward, reports to base over rednet, stops when storage is full,
-- and listens for "stop" / "go" / "speed <n>" commands from base.
local link = peripheral.find("contraption_link") or error("Not on a moving contraption")
peripheral.find("modem", rednet.open)
local PROTO, SPEED, DIR = "drill", 3, "east"   -- change DIR to the way your rails go

link.setCartSpeed(SPEED, DIR)

local function status()
  local p, s = link.getPosition(), link.getStorageSummary()
  return {
    x = p.blockX, y = p.blockY, z = p.blockZ,
    speed = link.getVelocity().speed,
    stopped = link.isStopped(),
    mining = link.getMining(),
    usedSlots = s.usedSlots, slots = s.slots,
  }
end

parallel.waitForAny(
  function() -- report every 2 s, brake when full
    while true do
      local st = status()
      if st.slots > 0 and st.usedSlots >= st.slots then
        link.setStopped(true)
        st.note = "storage full, braking"
      end
      rednet.broadcast(st, PROTO)
      sleep(2)
    end
  end,
  function() -- commands from base
    while true do
      local _, msg = rednet.receive(PROTO .. "_cmd")
      if msg == "stop" then link.setStopped(true)
      elseif msg == "go" then link.setStopped(false) link.setCartSpeed(SPEED, DIR)
      elseif msg == "drills off" then link.setActorsActive(false, "create:mechanical_drill")
      elseif msg == "drills on" then link.setActorsActive(true)
      elseif type(msg) == "string" and msg:match("^speed ") then
        SPEED = tonumber(msg:sub(7)) or SPEED
        link.setCartSpeed(SPEED, DIR)
      end
    end
  end
)
