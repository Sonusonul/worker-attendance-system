package hrms.entity;

import jakarta.persistence.*;
import lombok.*;

@Entity
@Table(
    name = "sites",
    indexes = {
        @Index(name = "idx_site_active", columnList = "active"),
        @Index(name = "idx_site_name", columnList = "site_name")
    }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Site {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "site_name", nullable = false, length = 150)
    private String siteName;

    @Column(nullable = false, length = 255)
    private String location;

    @Column(nullable = false)
    private boolean active = true;
}
