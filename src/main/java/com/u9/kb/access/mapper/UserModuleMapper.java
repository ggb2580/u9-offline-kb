package com.u9.kb.access.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.u9.kb.access.entity.UserModule;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Param;

public interface UserModuleMapper extends BaseMapper<UserModule> {

    @Delete("DELETE FROM kb_user_module WHERE user_id = #{userId} AND source = #{source}")
    int deletePhysicalByUserAndSource(@Param("userId") Long userId, @Param("source") String source);

    @Delete("DELETE FROM kb_user_module WHERE user_id = #{userId} AND module_code = #{code} AND source = #{source}")
    int deletePhysicalByUserAndCode(@Param("userId") Long userId, @Param("code") String code, @Param("source") String source);
}
