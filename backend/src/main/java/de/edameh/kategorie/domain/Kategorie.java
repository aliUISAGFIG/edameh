package de.edameh.kategorie.domain;


import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;


@Entity
@Table(name = "kategorien")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Kategorie {

@Id
@GeneratedValue(strategy = GenerationType.IDENTITY)
private Long id;

@Column(name = "name" , nullable = false , unique = true)
private String name;

}
