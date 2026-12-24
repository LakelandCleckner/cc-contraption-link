-- base.lua : runs on a computer at base with a wireless (ender) modem.
-- Shows the drill's status; type stop / go / speed 5 / drills off / drills on.
peripheral.find("modem", rednet.open)
parallel.waitForAny(
  function()
    while true do
      local _, st = rednet.receive("drill")
      if type(st) == "table" then
        local m = st.mining[1]
        print(("%d %d %d  %.1f b/s %s  slots %d/%d %s"):format(st.x, st.y, st.z, st.speed,
          st.stopped and "STOPPED" or "", st.usedSlots, st.slots, m and ("mining " .. m.name) or ""))
        if st.note then print("  " .. st.note) end
      end
    end
  end,
  function()
    while true do
      rednet.broadcast(read(), "drill_cmd")
    end
  end
)
