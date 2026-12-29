package com.ariaplume.es.user.mapper;

import com.ariaplume.es.user.entity.AppUser;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface AppUserMapper {

    int insert(AppUser appUser);

    AppUser selectById(@Param("id") Long id);

    AppUser selectByIdForUpdate(@Param("id") Long id);

    AppUser selectByUsername(@Param("username") String username);
}
