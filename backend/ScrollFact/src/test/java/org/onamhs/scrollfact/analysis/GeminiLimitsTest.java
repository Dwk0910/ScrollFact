package org.onamhs.scrollfact.analysis;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import java.util.*;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;
class GeminiLimitsTest {
    private GeminiCaller caller() { return new GeminiCaller(new GeminiCallPolicy(2,4,1000,5000,4,0,180000,1)); }
    @Test void savesAndRestoresPerModelSettings() {
        var repo=mock(GeminiLimitRepository.class);var caller=caller();var service=new GeminiLimitsService(repo,caller);
        when(repo.findById("model-a")).thenReturn(Optional.empty());
        service.save("model-a",20,1000000);
        verify(repo).saveAndFlush(argThat(row->row.model.equals("model-a")&&row.rpm==20&&row.tpm==1000000));
        assertThat(caller.limits("model-a").rpm()).isEqualTo(20);
        assertThat(caller.limits("model-b").rpm()).isEqualTo(4);
        when(repo.findAll()).thenReturn(List.of(new GeminiLimit("model-a",20,1000000)));
        var restarted=caller();new GeminiLimitsService(repo,restarted).restore();
        assertThat(restarted.limits("model-a").rpm()).isEqualTo(20);
        assertThatThrownBy(()->service.save("model-a",0,100)).isInstanceOf(ApiFailure.class);
        assertThat(caller.limits("model-a").rpm()).isEqualTo(20);
    }
    @Test void rejectsRemoteAndStaleModelWithoutChangingLimits() {
        var service=mock(GeminiLimitsService.class);var reader=mock(ActiveReader.class);var profiles=mock(ProfileService.class);
        var controller=new GeminiLimitsController(service,reader,profiles);var request=new MockHttpServletRequest();
        request.setRemoteAddr("192.0.2.1");assertThatThrownBy(()->controller.get(request)).isInstanceOf(ApiFailure.class);
        request.setRemoteAddr("127.0.0.1");when(reader.status()).thenReturn(Map.of("configured",true,"provider","Google Gemini","model","model-a"));
        when(profiles.status()).thenReturn(Map.of("id","alice"));
        assertThatThrownBy(()->controller.save(new GeminiLimitsController.Input("alice","model-b",20,1000000),request)).isInstanceOf(ApiFailure.class);
        verifyNoInteractions(service);
        controller.save(new GeminiLimitsController.Input("alice","model-a",20,1000000),request);
        verify(service).save("model-a",20,1000000);
    }
    @Test void databaseFailureDoesNotChangeLiveLimits() {
        var repo=mock(GeminiLimitRepository.class);var caller=caller();var service=new GeminiLimitsService(repo,caller);
        when(repo.saveAndFlush(any())).thenThrow(new IllegalStateException("disk unavailable"));
        assertThatThrownBy(()->service.save("model-a",20,1000000)).isInstanceOf(IllegalStateException.class);
        assertThat(caller.limits("model-a").rpm()).isEqualTo(4);
    }
}
