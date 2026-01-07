--- 1.参数列表
local voucherId = ARGV[1]
local userId = ARGV[2]

--- 2.数据key
local stockKey = 'seckill:stock:' .. voucherId
local orderKey = 'seckill:order:' .. voucherId

--- 3.脚本业务

-- 3.1 获取库存
local stock = redis.call('get', stockKey)
if not stock then
    return 3   -- 库存不存在
end

stock = tonumber(stock)
if stock <= 0 then
    return 1   -- 库存不足
end

-- 3.2 判断用户是否已经下单
if redis.call('sismember', orderKey, userId) == 1 then
    return 2   -- 已经下单
end

-- 3.3 扣库存
redis.call('decr', stockKey)

-- 3.4 下单
redis.call('sadd', orderKey, userId)

return 0       -- 下单成功
