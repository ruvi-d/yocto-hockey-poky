-- SPDX-License-Identifier: MIT
-- Post-install script of the hockey-update-os and hockey-update-full
-- bundles: a placeholder.
--
-- SWUpdate runs postinst() after it has written the new slot (and, with
-- hockey-update-full, the bootloader), and before it switches slots in the
-- U-Boot environment. If it fails, the update fails and the board keeps booting the
-- running slot. This is where a migration of the shared data partition for
-- the new software would go, for example of a database schema. For now it
-- only counts the installs in /data/hockey/update-count.

local dir = "/data/hockey"
local counter = dir .. "/update-count"

function postinst()
	local count = 0
	local f = io.open(counter, "r")
	if f then
		count = tonumber(f:read("*l")) or 0
		f:close()
	end
	count = count + 1

	os.execute("mkdir -p " .. dir)
	local tmp = counter .. ".tmp"
	local err
	f, err = io.open(tmp, "w")
	if not f then
		return false, "update-counter: cannot write " .. tmp .. ": " .. tostring(err)
	end
	f:write(count, "\n")
	f:close()
	-- Flush before the rename, so that a power cut leaves the old count or
	-- the new one, never an empty file.
	os.execute("sync")
	local ok
	ok, err = os.rename(tmp, counter)
	if not ok then
		return false, "update-counter: cannot rename " .. tmp .. ": " .. tostring(err)
	end
	return true, "update-counter: update-count=" .. count
end
