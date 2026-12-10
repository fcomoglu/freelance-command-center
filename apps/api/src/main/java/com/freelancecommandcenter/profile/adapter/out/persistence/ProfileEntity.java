package com.freelancecommandcenter.profile.adapter.out.persistence;

import com.freelancecommandcenter.profile.domain.Profile;
import com.freelancecommandcenter.shared.id.WorkspaceId;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.util.UUID;

@Entity
@Table(schema = "profile", name = "profiles")
class ProfileEntity {

    @Id
    private UUID workspaceId;

    private String text;

    protected ProfileEntity() {}

    ProfileEntity(UUID workspaceId) {
        this.workspaceId = workspaceId;
    }

    void apply(Profile profile) {
        text = profile.text();
    }

    Profile toDomain() {
        return Profile.restore(new WorkspaceId(workspaceId), text);
    }
}
