package com.nba.predict.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.nba.predict.entity.PlayerRating;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface PlayerRatingMapper extends BaseMapper<PlayerRating> {
}
