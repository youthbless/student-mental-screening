package com.sms.service.shared;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.sms.entity.ConsentRecord;
import com.sms.mapper.*;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.mockito.ArgumentMatchers.*;

class ConsentServiceTest {
    @BeforeAll static void init() { TableInfoHelper.initTableInfo(new MapperBuilderAssistant(new MybatisConfiguration(),"test"),ConsentRecord.class); }
    @Test void oldAgreementDoesNotAuthorizeNewCollectionPurpose() {
        var mapper=mock(ConsentRecordMapper.class);var row=new ConsentRecord();row.setVersion("1.0");row.setAgreed(true);
        when(mapper.selectOne(any())).thenReturn(row);
        assertFalse(new ConsentService(mapper,mock(UserMapper.class),mock(ScreeningIntakeMapper.class)).hasAgreed(7L));
    }
    @Test void withdrawalRevokesSharingInSameTransactionPathAfterUserLock() {
        var mapper=mock(ConsentRecordMapper.class);var users=mock(UserMapper.class);var intakes=mock(ScreeningIntakeMapper.class);
        new ConsentService(mapper,users,intakes).withdraw(7L);
        var order=inOrder(users,mapper,intakes);order.verify(users).selectForUpdate(7L);order.verify(mapper).insert(any(ConsentRecord.class));order.verify(intakes).revokeSharing(7L);
    }
    @Test void renewedAgreementDoesNotRestorePreviousSharing() {
        var mapper=mock(ConsentRecordMapper.class);var intakes=mock(ScreeningIntakeMapper.class);
        new ConsentService(mapper,mock(UserMapper.class),intakes).agree(7L);verifyNoInteractions(intakes);
    }
}
