package com.hmdp.service.impl;

import cn.hutool.core.util.BooleanUtil;
import cn.hutool.core.util.StrUtil;
import cn.hutool.json.JSONObject;
import cn.hutool.json.JSONUtil;
import com.baomidou.mybatisplus.core.toolkit.StringUtils;
import com.hmdp.dto.Result;
import com.hmdp.entity.Shop;
import com.hmdp.mapper.ShopMapper;
import com.hmdp.service.IShopService;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.hmdp.utils.CacheClient;
import com.hmdp.utils.RedisData;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.sql.Time;
import java.time.LocalDateTime;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import static com.hmdp.utils.RedisConstants.*;

/**
 * <p>
 *  服务实现类
 * </p>
 *
 * @author 虎哥
 * @since 2021-12-22
 */
@Service
@Slf4j
public class ShopServiceImpl extends ServiceImpl<ShopMapper, Shop> implements IShopService {

    @Autowired
    private StringRedisTemplate stringRedisTemplate;

    @Autowired
    private CacheClient cacheClient;

    private static final ExecutorService CACHE_REBUILD_EXECUTOR = Executors.newFixedThreadPool(10);

//    /**
//     * 获取锁
//     * @param key
//     * @return
//     */
//    private boolean tryLock(String key){
//        Boolean flag = stringRedisTemplate.opsForValue().setIfAbsent(key, "1", 10, TimeUnit.SECONDS);
//        return BooleanUtil.isTrue(flag);
//    }
//
//    /**
//     * 释放锁
//     * @param key
//     */
//    private void unlock(String key){
//        stringRedisTemplate.delete(key);
//    }

    @Override
    public Result queryById(Long id) {
        //Shop shop = queryWithPassThrough(id);

        //使用互斥锁
        //Shop shop = queryWithMutex(id);

        //使用逻辑过期
        //Shop shop = queryWithLogicalExpire(id);

        Shop shop = cacheClient.queryWithPathThrough(CACHE_SHOP_KEY, id, Shop.class, this::getById, CACHE_SHOP_TTL, TimeUnit.MINUTES);

        //Shop shop = cacheClient.queryWithLogicalExpire(CACHE_SHOP_KEY, id, Shop.class, this::getById, 20L, TimeUnit.SECONDS);

        if (shop == null) {
            return Result.fail("店铺不存在");
        }

        return Result.ok(shop);
    }

//    /**
//     * 逻辑过期解决缓存击穿
//     * @param id
//     * @return
//     */
//    public Shop queryWithLogicalExpire(Long id){
//        String key = CACHE_SHOP_KEY + id;
//        String shopJson = stringRedisTemplate.opsForValue().get(key);
//        if (StringUtils.isBlank(shopJson)){
//            return null;
//        }
//        //拿到redisData
//        RedisData redisData = JSONUtil.toBean(shopJson, RedisData.class);
//        LocalDateTime expireTime = redisData.getExpireTime();
//        Shop shop = JSONUtil.toBean((JSONObject) redisData.getData(), Shop.class);
//        //如果没过期，直接返回
//        if (expireTime.isAfter(LocalDateTime.now())){
//            return shop;
//        }
//        log.info("redis数据已过期");
//        //如果过期，尝试获取锁
//        String locaKey = "CACHE_SHOP_KEY_" + id;
//        boolean isLock = tryLock(locaKey);
//        if (isLock){
//            //double check
//            String tempShop = stringRedisTemplate.opsForValue().get(key);
//            if (StringUtils.isBlank(tempShop)){
//                return null;
//            }
//            //开启新线程进行redis更新
//            CACHE_REBUILD_EXECUTOR.submit(() -> {
//                try {
//                    Thread.sleep(200L);
//                    saveShop2Redis(id,20L);
//                } catch (InterruptedException e) {
//                    throw new RuntimeException(e);
//                } finally {
//                    unlock(locaKey);
//                }
//            });
//        }
//        return shop;
//    }
//    /**
//     * 使用添加空值的方法解决缓存穿透
//     * @param id
//     * @return
//     */
//    public Shop queryWithPassThrough(Long id){
//        String key = CACHE_SHOP_KEY + id;
//        //查询redis
//        String shopJson = stringRedisTemplate.opsForValue().get(CACHE_SHOP_KEY + id);
//        //查到真实结果，返回
//        if (StrUtil.isNotBlank(shopJson)) {
//            return JSONUtil.toBean(shopJson, Shop.class);
//        }
//        //判断是否为空值
//        if (shopJson != null){
//            return null;
//        }
//
//        //没查到，查询数据库
//        Shop shop = getById(id);
//        //没查到，给redis添加null值，返回错误
//        if (shop == null) {
//            //写入空值
//            stringRedisTemplate.opsForValue().set(key,"",CACHE_NULL_TTL,TimeUnit.MINUTES);
//            return null;
//        }
//        //查到结果，讲结果写入redis
//        if (shop != null) {
//            stringRedisTemplate.opsForValue().set(CACHE_SHOP_KEY + id, JSONUtil.toJsonStr(shop),CACHE_SHOP_TTL, TimeUnit.MINUTES);
//        }
//        //返回结果
//        return shop;
//    }
//
//    /**
//     * 使用互斥锁
//     * @param id
//     * @return
//     */
//    public Shop queryWithMutex(Long id){
//        String key = CACHE_SHOP_KEY + id;
//        //查询redis
//        String shopJson = stringRedisTemplate.opsForValue().get(key);
//        //查到真实结果，返回
//        if (StrUtil.isNotBlank(shopJson)) {
//            return JSONUtil.toBean(shopJson, Shop.class);
//        }
//        //判断是否为空值
//        if (shopJson != null){
//            return null;
//        }

        //实现缓存重建:
        //获取互斥锁
//        String lockKey = "lock:shop:" + id;
//        Shop shop = null;
//        try {
//            boolean isLock = tryLock(lockKey);
//            //获取失败，休眠后重试
//            if (!isLock) {
//                Thread.sleep(50);
//                return queryWithMutex(id);
//            }
//            //获取成功，根据id查询数据库
//            String shopJsonAgain = stringRedisTemplate.opsForValue().get(key);
//            if (StrUtil.isNotBlank(shopJsonAgain)) {
//                return JSONUtil.toBean(shopJsonAgain, Shop.class);
//            }
//            //缓存内容为" "
//            if (shopJsonAgain != null){
//                return null;
//            }
//            shop = getById(id);
//            //模拟重建延时
//            //Thread.sleep(300);
//            //没查到，给redis添加null值，返回错误
//            if (shop == null) {
//                //写入空值
//                stringRedisTemplate.opsForValue().set(key,"",CACHE_NULL_TTL,TimeUnit.MINUTES);
//                return null;
//            }
//            //查到结果，将结果写入redis
//            if (shop != null) {
//                stringRedisTemplate.opsForValue().set(CACHE_SHOP_KEY + id, JSONUtil.toJsonStr(shop),CACHE_SHOP_TTL, TimeUnit.MINUTES);
//            }
//        } catch (InterruptedException e) {
//            throw new RuntimeException(e);
//        } finally {
//            unlock(lockKey);
//        }
//        //返回结果
//        return shop;
//    }

    /**
     * 更新操作：先更新数据库，再删除缓存
     * @param shop
     * @return
     */
    @Override
    @Transactional
    public Result update(Shop shop) {
        Long id = shop.getId();
        if (id == null) {
            return Result.fail("店铺id不能为空");
        }
        updateById(shop);
        stringRedisTemplate.delete(CACHE_SHOP_KEY + id);
        return Result.ok();
    }

    /**
     * 逻辑过期
     * @param id
     * @param expireSeconds
     */
    public void saveShop2Redis(Long id,Long expireSeconds) throws InterruptedException {
        Shop shop = getById(id);
        RedisData redisData = new RedisData();
        Thread.sleep(200L);
        redisData.setData(shop);
        redisData.setExpireTime(LocalDateTime.now().plusSeconds(expireSeconds));

        stringRedisTemplate.opsForValue().set(CACHE_SHOP_KEY + id,JSONUtil.toJsonStr(redisData));
    }
}
