package com.employmentplatform.report.repository;

import java.sql.ResultSet;

import com.employmentplatform.report.domain.RecruitmentReport.Filter;
import com.employmentplatform.report.domain.RecruitmentReport.Metric;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.RowCallbackHandler;
import org.springframework.jdbc.core.simple.JdbcClient;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;

class ReportRepositoryTest {
    @Test
    void countsIncludeTheFirstRowAlreadySelectedByJdbc() throws Exception {
        var jdbc = mock(JdbcClient.class);
        var statement = mock(JdbcClient.StatementSpec.class, RETURNS_SELF);
        when(jdbc.sql(anyString())).thenReturn(statement);
        var row = mock(ResultSet.class);
        when(row.getString(1)).thenReturn("REPLIES");
        when(row.getLong(2)).thenReturn(1L);
        doAnswer(call -> {
            call.getArgument(0, RowCallbackHandler.class).processRow(row);
            return null;
        }).when(statement).query(any(RowCallbackHandler.class));

        var totals = new ReportRepository(jdbc).counts(new Filter(null, null, null, null, null));

        assertThat(totals).containsEntry(Metric.REPLIES, 1L);
        verify(row, never()).next();
    }
}
