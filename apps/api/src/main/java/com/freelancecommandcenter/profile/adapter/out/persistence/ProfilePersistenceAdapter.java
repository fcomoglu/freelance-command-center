package com.freelancecommandcenter.profile.adapter.out.persistence;

import com.freelancecommandcenter.profile.application.port.out.ProfileRepository;
import com.freelancecommandcenter.profile.domain.Profile;
import com.freelancecommandcenter.shared.id.WorkspaceId;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Component;

@Component
class ProfilePersistenceAdapter implements ProfileRepository {

    private final ProfileJpaRepository profiles;

    ProfilePersistenceAdapter(ProfileJpaRepository profiles) {
        this.profiles = profiles;
    }

    @Override
    public Optional<Profile> find(WorkspaceId workspaceId) {
        return profiles.findById(workspaceId.value()).map(ProfileEntity::toDomain);
    }

    @Override
    public void save(Profile profile) {
        UUID id = profile.workspaceId().value();
        ProfileEntity entity = profiles.findById(id).orElseGet(() -> new ProfileEntity(id));
        entity.apply(profile);
        profiles.save(entity);
    }
}
