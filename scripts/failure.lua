-- failure.lua
--
-- wrk2 request script used to fault-inject the servers under test
-- (ThreadTest / VirtualTest / ActorTest). Each generated request has an
-- independent FAILURE_PERCENT% chance of being tagged as a "failure"
-- request via an "X-Fault: failure" header. When one of these reaches the
-- server, RequestUtil.isFailureRequest() in the Java code recognizes it and
-- the handling thread/virtual thread/actor deliberately crashes after
-- responding.
--
-- FAILURE_PERCENT is read from the environment (0-100) so MonitorRunner can
-- sweep failure rates without editing this file; it defaults to 30 if unset
-- or not a number.

local failure_percent = tonumber(os.getenv("FAILURE_PERCENT")) or 30

math.randomseed(os.time())

request = function()
    if math.random(1, 100) <= failure_percent then
        wrk.headers["X-Fault"] = "failure"
    else
        wrk.headers["X-Fault"] = nil
    end
    return wrk.format(nil, nil, nil, nil)
end
